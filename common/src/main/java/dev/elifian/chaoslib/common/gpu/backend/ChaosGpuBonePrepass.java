package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAttributeType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

@ClientOnly
final class ChaosGpuBonePrepass implements ChaosGpuBoneResolveBackend {
    private static final int MAX_CACHED_POSES_PER_MESH = 512;
    private static final String PREPASS_VERTEX_SHADER =
            "assets/chaoslib/shaders/internal/bone_resolve/transform_feedback.vsh";
    private static final String PREPASS_FRAGMENT_SHADER =
            "assets/chaoslib/shaders/internal/transform_feedback/passthrough_150.fsh";
    private static final Map<ChaosGpuGeoMesh, MeshState> CACHE = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<UploadBuffer> LOCAL_POSE_UPLOAD_BUFFER =
            ThreadLocal.withInitial(UploadBuffer::new);
    private static final ThreadLocal<UploadBuffer> IDENTITY_UPLOAD_BUFFER = ThreadLocal.withInitial(UploadBuffer::new);
    private static final ThreadLocal<ReadbackBuffer> RESOLVED_READBACK_BUFFER =
            ThreadLocal.withInitial(ReadbackBuffer::new);
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static final ChaosGpuHostState HOST_STATE = new ChaosGpuHostState();
    private static ChaosGpuPipeline pipeline;
    private static int localPoseSamplerLocation = -1;
    private static int previousResolvedSamplerLocation = -1;
    private static int resolveDepthLocation = -1;
    private static int localPoseBaseLocation = -1;
    private static ChaosGpuBuffer localPoseBuffer;
    private static ChaosGpuTexture localPoseTexture;

    @Override
    public boolean isSupported() {
        return ChaosGpu.executor().supports(ChaosGpuFeature.TEXTURE_BUFFER) && ChaosGpu.executor()
                .supports(ChaosGpuFeature.GLSL_150);
    }

    @Override
    public void invalidateAll() {
        synchronized (CACHE) {
            for (MeshState state : CACHE.values()) {
                state.close();
            }
            CACHE.clear();
        }

        if (pipeline != null) {
            pipeline.close();
            pipeline = null;
            localPoseSamplerLocation = -1;
            previousResolvedSamplerLocation = -1;
            resolveDepthLocation = -1;
            localPoseBaseLocation = -1;
        }
        if (localPoseTexture != null) {
            localPoseTexture.close();
            localPoseTexture = null;
        }
        if (localPoseBuffer != null) {
            localPoseBuffer.close();
            localPoseBuffer = null;
        }
    }

    @Override
    public void invalidateLocalPose(Object localPoseData, ChaosGpuTexture localPoseTexture) {
        synchronized (CACHE) {
            for (MeshState state : CACHE.values()) {
                state.invalidateLocalPose(localPoseData);
            }
        }
    }

    @Override
    public ChaosGpuTexture resolveAndBind(ChaosGpuGeoMesh mesh, Object localPoseData) {
        if (!isSupported()) {
            return null;
        }

        ensureProgram();
        if (pipeline == null || localPoseSamplerLocation == -1 || previousResolvedSamplerLocation == -1
                || resolveDepthLocation == -1) {
            return null;
        }

        MeshState state = CACHE.computeIfAbsent(mesh, MeshState::new);
        CachedResolvedPose cachedPose = state.cacheByPoseRef.get(localPoseData);
        if (cachedPose != null) {
            ChaosGpu.executor().bindHost(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES,
                    cachedPose.texture()));
            return cachedPose.texture();
        }

        ChaosGpuTexture localPose = ChaosGpuAnimationPoseStorage.textureIdFor(localPoseData);
        if (localPose == null) {
            if (!(localPoseData instanceof float[] rawLocalPoseData) || rawLocalPoseData.length != state.boneCount
                    * 16) {
                return null;
            }
            uploadLocalPoseData(rawLocalPoseData);
            localPose = localPoseTexture;
        }
        uploadIdentityPoseData(state.boneCount, state.workingBuffers[0], state.workingTextures[0]);

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
        try (ChaosGpuRenderPass pass = gpu.beginRenderPass("ChaosGpuBonePrepass.resolveAndBind")) {
            pass.setPipeline(pipeline);
            try {
                pass.bind(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_RESOLVE_LOCAL_POSE, localPose));
                pass.uniformInt(localPoseSamplerLocation, ChaosGpuLayout.UNIT_BONE_RESOLVE_LOCAL_POSE);
                if (localPoseBaseLocation != -1) {
                    pass.uniformInt(localPoseBaseLocation, ChaosGpuAnimationPoseStorage.poseBaseFor(localPoseData));
                }
                if (gpu.failIfErrored("ChaosGpuBonePrepass.resolveAndBind.localPoseSetup")) {
                    return null;
                }

                int previousIndex = 0;
                int currentIndex = 1;
                for (int depth = 0; depth <= state.maxBoneDepth; depth++) {
                    pass.bind(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_RESOLVE_PREVIOUS,
                            state.workingTextures[previousIndex]));
                    pass.uniformInt(previousResolvedSamplerLocation, ChaosGpuLayout.UNIT_BONE_RESOLVE_PREVIOUS);
                    pass.uniformInt(resolveDepthLocation, depth);

                    pass.rasterizerDiscard(true);
                    pass.bind(BINDINGS.clear().feedback(0, state.workingBuffers[currentIndex]));
                    pass.setVertexInput(state.boneVertexInput);
                    pass.beginFeedback(ChaosGpuPrimitive.POINTS);
                    pass.draw(ChaosGpuPrimitive.POINTS, 0, state.boneCount);
                    pass.endFeedback();
                    ensureTransformFeedbackWritesVisible(pass);
                    pass.bind(BINDINGS.clear().feedback(0, null));
                    pass.setVertexInput(null);
                    pass.rasterizerDiscard(false);
                    if (gpu.failIfErrored("ChaosGpuBonePrepass.resolveAndBind.depth." + depth)) {
                        return null;
                    }

                    int swap = previousIndex;
                    previousIndex = currentIndex;
                    currentIndex = swap;
                }
                CachedResolvedPose resolvedPose = state.cacheResolvedPose(localPoseData,
                        state.workingBuffers[previousIndex]);
                pass.bind(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES, resolvedPose.texture()));
                return resolvedPose.texture();
            } finally {
                pass.bind(BINDINGS.clear()
                        .textureBuffer(ChaosGpuLayout.UNIT_BONE_RESOLVE_LOCAL_POSE, null)
                        .textureBuffer(ChaosGpuLayout.UNIT_BONE_RESOLVE_PREVIOUS, null));
                gpu.restoreHostState(HOST_STATE);
            }
        }
    }

    @Override
    public float[] resolveAndRead(ChaosGpuGeoMesh mesh, Object localPoseData) {
        if (!isSupported()) {
            return null;
        }

        ensureProgram();
        if (pipeline == null || localPoseSamplerLocation == -1 || previousResolvedSamplerLocation == -1
                || resolveDepthLocation == -1) {
            return null;
        }

        MeshState state = CACHE.computeIfAbsent(mesh, MeshState::new);
        CachedResolvedPose cachedPose = state.cacheByPoseRef.get(localPoseData);
        if (cachedPose == null) {
            if (this.resolveAndBind(mesh, localPoseData) == null) {
                return null;
            }
            cachedPose = state.cacheByPoseRef.get(localPoseData);
            if (cachedPose == null) {
                return null;
            }
        }

        return RESOLVED_READBACK_BUFFER.get().read(cachedPose.buffer(), state.boneCount);
    }

    private static void ensureTransformFeedbackWritesVisible(ChaosGpuPass pass) {
        if (ChaosGpu.executor().supports(ChaosGpuFeature.MEMORY_BARRIER)) {
            pass.barrier(ChaosGpuBarrier.TRANSFORM_FEEDBACK | ChaosGpuBarrier.TEXTURE_FETCH
                    | ChaosGpuBarrier.BUFFER_UPDATE);
            return;
        }

        ChaosGpu.executor().finish();
    }

    @Override
    public void prewarm() {
        ensureProgram();
    }

    private static void ensureProgram() {
        if (pipeline != null) {
            return;
        }

        ChaosGpuPipeline created = ChaosGpu.executor()
                .createPipeline(ChaosGpuPipelineDescriptor.draw("ChaosGpuBonePrepass",
                        ChaosGpuShaderSource.resource(PREPASS_VERTEX_SHADER),
                        ChaosGpuShaderSource.resource(PREPASS_FRAGMENT_SHADER))
                .attribute("BoneIndex", 0)
                .attribute("BoneDepth", 1)
                .feedback("TfPose0", "TfPose1", "TfPose2", "TfPose3"));

        pipeline = created;
        localPoseSamplerLocation = created.uniform("LocalBonePoseSampler");
        previousResolvedSamplerLocation = created.uniform("PreviousResolvedBoneSampler");
        resolveDepthLocation = created.uniform("ResolveDepth");
        localPoseBaseLocation = created.uniform("LocalPoseBase");
        ChaosGpu.executor().checkErrors("ChaosGpuBonePrepass.ensureProgram.uniforms");
    }

    private static void uploadLocalPoseData(float[] localPoseData) {
        FloatBuffer buffer = LOCAL_POSE_UPLOAD_BUFFER.get().prepare(localPoseData);
        if (localPoseBuffer == null) {
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            localPoseBuffer = gpu.createBuffer("ChaosGpuBonePrepass.localPose", (long) buffer.remaining() * Float.BYTES,
                    ChaosGpuBufferUsage.DYNAMIC);
            localPoseTexture = gpu.createTextureBuffer("ChaosGpuBonePrepass.localPose", localPoseBuffer,
                    ChaosGpuTextureBufferFormat.RGBA32F);
        }
        uploadTextureBufferData(localPoseBuffer, localPoseTexture, buffer, "ChaosGpuBonePrepass.uploadLocalPoseData");
    }

    private static void uploadIdentityPoseData(int boneCount, ChaosGpuBuffer buffer, ChaosGpuTexture texture) {
        float[] identityData = new float[boneCount * 16];
        for (int i = 0; i < boneCount; i++) {
            int offset = i * 16;
            identityData[offset] = 1.0f;
            identityData[offset + 5] = 1.0f;
            identityData[offset + 10] = 1.0f;
            identityData[offset + 15] = 1.0f;
        }

        uploadTextureBufferData(buffer, texture, IDENTITY_UPLOAD_BUFFER.get().prepare(identityData),
                "ChaosGpuBonePrepass.uploadIdentityPoseData");
    }

    private static void uploadTextureBufferData(ChaosGpuBuffer buffer, ChaosGpuTexture texture, FloatBuffer data,
            String stage) {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.resizeBuffer(buffer, (long) data.remaining() * Float.BYTES, 0L);
        gpu.writeBuffer(buffer, 0L, data);
        gpu.retargetTextureBuffer(texture, buffer, ChaosGpuTextureBufferFormat.RGBA32F);
        gpu.checkErrors(stage);
    }

    private static final class MeshState implements AutoCloseable {
        private final int boneCount;
        private final int maxBoneDepth;
        private final ChaosGpuBuffer boneVertexBuffer;
        private final ChaosGpuVertexInput boneVertexInput;
        private final ChaosGpuBuffer[] workingBuffers = new ChaosGpuBuffer[2];
        private final ChaosGpuTexture[] workingTextures = new ChaosGpuTexture[2];
        private final IdentityHashMap<Object, CachedResolvedPose> cacheByPoseRef = new IdentityHashMap<>();
        private final ArrayDeque<Object> cacheOrder = new ArrayDeque<>();

        private MeshState(ChaosGpuGeoMesh mesh) {
            this.boneCount = mesh.getIndexedBones().size();
            this.maxBoneDepth = mesh.getMaxBoneDepth();
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            long byteSize = (long) this.boneCount * 16L * Float.BYTES;
            for (int index = 0; index < 2; index++) {
                this.workingBuffers[index] = gpu.createBuffer("ChaosGpuBonePrepass.working." + index, byteSize,
                        ChaosGpuBufferUsage.DYNAMIC);
                this.workingTextures[index] = gpu.createTextureBuffer("ChaosGpuBonePrepass.working." + index,
                        this.workingBuffers[index], ChaosGpuTextureBufferFormat.RGBA32F);
            }
            this.boneVertexBuffer = createBoneIndexBuffer(mesh, this.boneCount);
            this.boneVertexInput =
                    gpu.createVertexInput(ChaosGpuVertexInputDescriptor.create("ChaosGpuBonePrepass.boneVertex")
                    .integers(0, this.boneVertexBuffer, 1, ChaosGpuAttributeType.SIGNED_INT, Integer.BYTES * 2, 0L)
                    .integers(1, this.boneVertexBuffer, 1, ChaosGpuAttributeType.SIGNED_INT, Integer.BYTES * 2,
                            Integer.BYTES));
        }

        private static ChaosGpuBuffer createBoneIndexBuffer(ChaosGpuGeoMesh mesh, int boneCount) {
            ByteBuffer buffer = MemoryUtil.memAlloc(boneCount * 2 * Integer.BYTES);
            try {
                for (int boneIndex = 0; boneIndex < boneCount; boneIndex++) {
                    buffer.putInt(boneIndex);
                    buffer.putInt(mesh.getBoneDepth(boneIndex));
                }
                buffer.flip();
                return ChaosGpu.executor().createBuffer("ChaosGpuBonePrepass.boneVertex", buffer,
                        ChaosGpuBufferUsage.STATIC);
            } finally {
                MemoryUtil.memFree(buffer);
            }
        }

        private CachedResolvedPose cacheResolvedPose(Object poseDataRef, ChaosGpuBuffer sourceBuffer) {
            CachedResolvedPose existing = this.cacheByPoseRef.get(poseDataRef);
            if (existing != null) {
                return existing;
            }

            CachedResolvedPose cachedPose;
            if (this.cacheOrder.size() >= MAX_CACHED_POSES_PER_MESH) {
                Object oldestRef = this.cacheOrder.removeFirst();
                cachedPose = this.cacheByPoseRef.remove(oldestRef);
                if (cachedPose == null) {
                    cachedPose = this.createCachedPose();
                }
            } else {
                cachedPose = this.createCachedPose();
            }
            long byteSize = (long) this.boneCount * 16L * Float.BYTES;
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            gpu.resizeBuffer(cachedPose.buffer(), byteSize, 0L);
            gpu.copyBuffer(sourceBuffer, cachedPose.buffer(), 0L, 0L, byteSize);
            ensureCopiedBufferVisible();
            gpu.checkErrors("ChaosGpuBonePrepass.MeshState.cacheResolvedPose");
            this.cacheByPoseRef.put(poseDataRef, cachedPose);
            this.cacheOrder.addLast(poseDataRef);
            return cachedPose;
        }

        private void invalidateLocalPose(Object poseDataRef) {
            CachedResolvedPose cachedPose = this.cacheByPoseRef.remove(poseDataRef);
            if (cachedPose != null) {
                this.cacheOrder.remove(poseDataRef);
                cachedPose.close();
            }
        }

        private CachedResolvedPose createCachedPose() {
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            long byteSize = (long) this.boneCount * 16L * Float.BYTES;
            ChaosGpuBuffer cacheBuffer = gpu.createBuffer("ChaosGpuBonePrepass.cachedPose", byteSize,
                    ChaosGpuBufferUsage.DYNAMIC);
            ChaosGpuTexture cacheTexture = gpu.createTextureBuffer("ChaosGpuBonePrepass.cachedPose", cacheBuffer,
                    ChaosGpuTextureBufferFormat.RGBA32F);
            return new CachedResolvedPose(cacheBuffer, cacheTexture);
        }

        private void ensureCopiedBufferVisible() {
            if (ChaosGpu.executor().supports(ChaosGpuFeature.MEMORY_BARRIER)) {
                ChaosGpu.executor().barrier(ChaosGpuBarrier.BUFFER_UPDATE | ChaosGpuBarrier.TEXTURE_FETCH);
                return;
            }

            ChaosGpu.executor().finish();
        }

        @Override
        public void close() {
            this.boneVertexBuffer.close();
            this.boneVertexInput.close();
            this.workingBuffers[0].close();
            this.workingBuffers[1].close();
            this.workingTextures[0].close();
            this.workingTextures[1].close();
            for (CachedResolvedPose cachedPose : this.cacheByPoseRef.values()) {
                cachedPose.close();
            }
        }
    }

    private record CachedResolvedPose(ChaosGpuBuffer buffer, ChaosGpuTexture texture) implements AutoCloseable {
        @Override
        public void close() {
            this.buffer.close();
            this.texture.close();
        }
    }

    private static final class UploadBuffer {
        private FloatBuffer buffer = MemoryUtil.memAllocFloat(16);

        private FloatBuffer prepare(float[] source) {
            if (this.buffer.capacity() < source.length) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocFloat(source.length);
            }

            this.buffer.clear();
            this.buffer.put(source);
            this.buffer.flip();
            return this.buffer;
        }
    }

    private static final class ReadbackBuffer {
        private FloatBuffer buffer = MemoryUtil.memAllocFloat(16);

        private float[] read(ChaosGpuBuffer source, int boneCount) {
            int floatCount = boneCount * 16;
            if (this.buffer.capacity() < floatCount) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocFloat(floatCount);
            }

            this.buffer.clear();
            this.buffer.limit(floatCount);
            ChaosGpu.executor().readBuffer(source, 0L, this.buffer);
            ChaosGpu.executor().checkErrors("ChaosGpuBonePrepass.ReadbackBuffer.read");
            float[] matrices = new float[floatCount];
            this.buffer.position(0);
            this.buffer.get(matrices);
            return matrices;
        }
    }
}

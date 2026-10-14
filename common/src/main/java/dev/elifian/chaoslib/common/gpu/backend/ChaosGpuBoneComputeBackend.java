package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.util.*;

@ClientOnly
final class ChaosGpuBoneComputeBackend implements ChaosGpuBoneResolveBackend {
    private static final int MAX_CACHED_POSES_PER_MESH = 512;
    private static final String COMPUTE_SHADER = "assets/chaoslib/shaders/internal/bone_resolve/compute.comp";
    private static final ThreadLocal<UploadBuffer> LOCAL_POSE_UPLOAD_BUFFER =
            ThreadLocal.withInitial(UploadBuffer::new);
    private static final ThreadLocal<ReadbackBuffer> RESOLVED_READBACK_BUFFER =
            ThreadLocal.withInitial(ReadbackBuffer::new);
    private static final Map<ChaosGpuGeoMesh, MeshState> CACHE = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static final ChaosGpuHostState HOST_STATE = new ChaosGpuHostState();
    private static ChaosGpuPipeline pipeline;
    private static int localPoseSamplerLocation = -1;
    private static int boneCountLocation = -1;
    private static int localPoseBaseLocation = -1;
    private static ChaosGpuBuffer localPoseBuffer;
    private static ChaosGpuTexture localPoseTexture;

    @Override
    public boolean isSupported() {
        return ChaosGpu.executor().supports(ChaosGpuFeature.COMPUTE) && ChaosGpu.executor()
                .supports(ChaosGpuFeature.TEXTURE_BUFFER);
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
            boneCountLocation = -1;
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
                state.invalidateLocalPose(localPoseData, localPoseTexture);
            }
        }
    }

    @Override
    public ChaosGpuTexture resolveAndBind(ChaosGpuGeoMesh mesh, Object localPoseData) {
        if (!isSupported()) {
            return null;
        }

        ensureProgram();
        if (pipeline == null || localPoseSamplerLocation == -1 || boneCountLocation == -1) {
            return null;
        }

        MeshState state = CACHE.computeIfAbsent(mesh, MeshState::new);
        ChaosGpuTexture poseTexture = ChaosGpuAnimationPoseStorage.textureIdFor(localPoseData);
        CachedResolvedPose cachedPose = state.getCachedPose(localPoseData, poseTexture);
        if (cachedPose != null) {
            bindResolvedTexture(cachedPose.texture());
            return cachedPose.texture();
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (poseTexture == null) {
            if (!(localPoseData instanceof float[] rawLocalPoseData) || rawLocalPoseData.length != state.boneCount
                    * 16) {
                return null;
            }
            ensureLocalPoseStorage();
            FloatBuffer buffer = LOCAL_POSE_UPLOAD_BUFFER.get().prepare(rawLocalPoseData);
            gpu.resizeBuffer(localPoseBuffer, (long) buffer.remaining() * Float.BYTES, 0L);
            gpu.writeBuffer(localPoseBuffer, 0L, buffer);
            ChaosGpu.executor().checkErrors("ChaosGpuBoneComputeBackend.resolveAndBind.uploadLocalPose.writeBuffer");
            gpu.retargetTextureBuffer(localPoseTexture, localPoseBuffer, ChaosGpuTextureBufferFormat.RGBA32F);
            ChaosGpu.executor()
                    .checkErrors("ChaosGpuBoneComputeBackend.resolveAndBind.uploadLocalPose.retargetTextureBuffer");
            poseTexture = localPoseTexture;
        }

        CachedResolvedPose resolvedPose = state.acquirePose(localPoseData, poseTexture);
        gpu.captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
        try (ChaosGpuComputePass pass = gpu.beginComputePass("ChaosGpuBoneComputeBackend.resolveAndBind")) {
            pass.setPipeline(pipeline);
            try {
                pass.bind(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_RESOLVE_LOCAL_POSE, poseTexture));
                pass.uniformInt(localPoseSamplerLocation, ChaosGpuLayout.UNIT_BONE_RESOLVE_LOCAL_POSE);
                pass.uniformInt(boneCountLocation, state.boneCount);
                if (localPoseBaseLocation != -1) {
                    pass.uniformInt(localPoseBaseLocation, ChaosGpuAnimationPoseStorage.poseBaseFor(localPoseData));
                }
                if (ChaosGpu.executor().failIfErrored("ChaosGpuBoneComputeBackend.resolveAndBind.uniforms")) {
                    return null;
                }
                pass.bind(BINDINGS.clear().storage(0, resolvedPose.buffer()));
                pass.dispatch(Math.max(1, (state.boneCount + ChaosGpuLayout.WORKGROUP_BONE_RESOLVE
                        - 1) / ChaosGpuLayout.WORKGROUP_BONE_RESOLVE), 1, 1);
                pass.barrier(ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.TEXTURE_FETCH
                        | ChaosGpuBarrier.TEXTURE_UPDATE);
                if (ChaosGpu.executor().failIfErrored("ChaosGpuBoneComputeBackend.resolveAndBind.dispatch")) {
                    return null;
                }
            } finally {
                pass.bind(BINDINGS.clear().storage(0, null).textureBuffer(ChaosGpuLayout.UNIT_BONE_RESOLVE_LOCAL_POSE,
                        null));
                gpu.restoreHostState(HOST_STATE);
            }
        }
        bindResolvedTexture(resolvedPose.texture());
        return resolvedPose.texture();
    }

    @Override
    public float[] resolveAndRead(ChaosGpuGeoMesh mesh, Object localPoseData) {
        if (!isSupported()) {
            return null;
        }

        ensureProgram();
        if (pipeline == null || localPoseSamplerLocation == -1 || boneCountLocation == -1) {
            return null;
        }

        MeshState state = CACHE.computeIfAbsent(mesh, MeshState::new);
        ChaosGpuTexture poseTexture = ChaosGpuAnimationPoseStorage.textureIdFor(localPoseData);
        CachedResolvedPose cachedPose = state.getCachedPose(localPoseData, poseTexture);
        if (cachedPose == null) {
            if (this.resolveAndBind(mesh, localPoseData) == null) {
                return null;
            }
            poseTexture = ChaosGpuAnimationPoseStorage.textureIdFor(localPoseData);
            cachedPose = state.getCachedPose(localPoseData, poseTexture);
            if (cachedPose == null) {
                return null;
            }
        }

        return RESOLVED_READBACK_BUFFER.get().read(cachedPose.buffer(), state.boneCount);
    }

    @Override
    public void prewarm() {
        ensureProgram();
        ensureLocalPoseStorage();
    }

    private static void ensureProgram() {
        if (pipeline != null) {
            return;
        }

        ChaosGpuPipeline created = ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.compute(
                "ChaosGpuBoneComputeBackend", ChaosGpuShaderSource.resource(COMPUTE_SHADER)));
        pipeline = created;
        localPoseSamplerLocation = created.uniform("LocalBonePoseSampler");
        boneCountLocation = created.uniform("BoneCount");
        localPoseBaseLocation = created.uniform("LocalPoseBase");
    }

    private static void ensureLocalPoseStorage() {
        if (localPoseBuffer != null) {
            return;
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        localPoseBuffer = gpu.createBuffer("ChaosGpuBoneComputeBackend.localPose", 0L, ChaosGpuBufferUsage.DYNAMIC);
        localPoseTexture = gpu.createTextureBuffer("ChaosGpuBoneComputeBackend.localPose", localPoseBuffer,
                ChaosGpuTextureBufferFormat.RGBA32F);
    }

    private static void bindResolvedTexture(ChaosGpuTexture texture) {
        ChaosGpu.executor().bindHost(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES, texture));
        ChaosGpu.executor().checkErrors("ChaosGpuBoneComputeBackend.bindResolvedTexture");
    }

    private static final class MeshState implements AutoCloseable {
        private final int boneCount;
        private final IdentityHashMap<Object, CachedResolvedPose> cacheByPoseRef = new IdentityHashMap<>();
        private final ArrayDeque<Object> cacheOrder = new ArrayDeque<>();
        private final LinkedHashMap<PoseKey, CachedResolvedPose> cacheByPoseKey = new LinkedHashMap<>(16, 0.75f, true);
        private final ArrayDeque<CachedResolvedPose> availablePoses = new ArrayDeque<>();

        private MeshState(ChaosGpuGeoMesh mesh) {
            this.boneCount = mesh.getIndexedBones().size();
        }

        private static PoseKey poseKey(Object poseDataRef, ChaosGpuTexture localPoseTexture) {
            return new PoseKey(localPoseTexture, ChaosGpuAnimationPoseStorage.poseBaseFor(poseDataRef));
        }

        private CachedResolvedPose getCachedPose(Object poseDataRef, ChaosGpuTexture localPoseTexture) {
            if (localPoseTexture != null) {
                return this.cacheByPoseKey.get(poseKey(poseDataRef, localPoseTexture));
            }

            return this.cacheByPoseRef.get(poseDataRef);
        }

        private CachedResolvedPose acquirePose(Object poseDataRef, ChaosGpuTexture localPoseTexture) {
            CachedResolvedPose cachedPose = this.getCachedPose(poseDataRef, localPoseTexture);
            if (cachedPose != null) {
                return cachedPose;
            }

            if (localPoseTexture != null) {
                CachedResolvedPose pose;
                if (this.cacheByPoseKey.size() >= MAX_CACHED_POSES_PER_MESH) {
                    Map.Entry<PoseKey, CachedResolvedPose> eldest = this.cacheByPoseKey.entrySet().iterator().next();
                    pose = eldest.getValue();
                    this.cacheByPoseKey.remove(eldest.getKey());
                } else {
                    pose = this.obtainPose();
                }

                this.cacheByPoseKey.put(poseKey(poseDataRef, localPoseTexture), pose);
                return pose;
            }

            CachedResolvedPose pose;
            if (this.cacheOrder.size() >= MAX_CACHED_POSES_PER_MESH) {
                Object oldestRef = this.cacheOrder.removeFirst();
                pose = this.cacheByPoseRef.remove(oldestRef);
                if (pose == null) {
                    pose = this.obtainPose();
                }
            } else {
                pose = this.obtainPose();
            }
            this.cacheByPoseRef.put(poseDataRef, pose);
            this.cacheOrder.addLast(poseDataRef);
            return pose;
        }

        private void invalidateLocalPose(Object poseDataRef, ChaosGpuTexture localPoseTexture) {
            if (localPoseTexture != null) {
                CachedResolvedPose cachedPose = this.cacheByPoseKey.remove(poseKey(poseDataRef, localPoseTexture));
                if (cachedPose != null) {
                    this.availablePoses.addLast(cachedPose);
                }
                return;
            }

            CachedResolvedPose cachedPose = this.cacheByPoseRef.remove(poseDataRef);
            if (cachedPose != null) {
                this.cacheOrder.remove(poseDataRef);
                this.availablePoses.addLast(cachedPose);
            }
        }

        private CachedResolvedPose obtainPose() {
            CachedResolvedPose reused = this.availablePoses.pollFirst();
            return reused != null ? reused : this.createPose();
        }

        private CachedResolvedPose createPose() {
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            long byteSize = (long) this.boneCount * 16L * Float.BYTES;
            ChaosGpuBuffer buffer = gpu.createBuffer("ChaosGpuBoneComputeBackend.resolvedPose", byteSize,
                    ChaosGpuBufferUsage.DYNAMIC);
            ChaosGpuTexture texture = gpu.createTextureBuffer("ChaosGpuBoneComputeBackend.resolvedPose", buffer,
                    ChaosGpuTextureBufferFormat.RGBA32F);
            return new CachedResolvedPose(buffer, texture);
        }

        @Override
        public void close() {
            for (CachedResolvedPose cachedPose : this.cacheByPoseRef.values()) {
                cachedPose.close();
            }
            for (CachedResolvedPose cachedPose : this.availablePoses) {
                cachedPose.close();
            }
            this.availablePoses.clear();
            for (CachedResolvedPose cachedPose : this.cacheByPoseKey.values()) {
                cachedPose.close();
            }
        }
    }

    private record PoseKey(ChaosGpuTexture texture, int poseBase) {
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

        private float[] read(ChaosGpuBuffer resolvedBuffer, int boneCount) {
            int floatCount = boneCount * 16;
            if (this.buffer.capacity() < floatCount) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocFloat(floatCount);
            }

            this.buffer.clear();
            this.buffer.limit(floatCount);
            ChaosGpu.executor().readBuffer(resolvedBuffer, 0L, this.buffer);
            ChaosGpu.executor().checkErrors("ChaosGpuBoneComputeBackend.ReadbackBuffer.read.readBuffer");
            float[] matrices = new float[floatCount];
            this.buffer.position(0);
            this.buffer.get(matrices);
            return matrices;
        }
    }
}

package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.cache.object.GeoLocator;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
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
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

@ClientOnly
public final class ChaosGpuLocatorDataStorage {
    private static final int MAX_CACHED_LOCATOR_POSES_PER_MESH = 16;
    private static final String COMPUTE_SHADER = "assets/chaoslib/shaders/internal/locator_resolve/compute.comp";
    private static final Map<ChaosGpuGeoMesh, MeshState> CACHE = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<UploadBuffer> DEFINITION_UPLOAD_BUFFER = ThreadLocal.withInitial(UploadBuffer::new);
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static final ChaosGpuHostState HOST_STATE = new ChaosGpuHostState();
    private static ChaosGpuPipeline pipeline;
    private static int resolvedBoneSamplerLocation = -1;
    private static int locatorDefinitionSamplerLocation = -1;
    private static int locatorCountLocation = -1;

    private ChaosGpuLocatorDataStorage() {
    }

    public static boolean isSupported() {
        return ChaosGpuBoneResolveDispatcher.isSupported() && ChaosGpu.executor().supports(ChaosGpuFeature.COMPUTE);
    }

    public static void prewarm() {
        if (isSupported()) {
            ensureProgram();
        }
    }

    public static void invalidateAll() {
        synchronized (CACHE) {
            for (MeshState state : CACHE.values()) {
                state.close();
            }
            CACHE.clear();
        }
        if (pipeline != null) {
            pipeline.close();
            pipeline = null;
            resolvedBoneSamplerLocation = -1;
            locatorDefinitionSamplerLocation = -1;
            locatorCountLocation = -1;
        }
    }

    public static boolean bindLocatorMatrices(ChaosGpuGeoMesh mesh, Object localPoseData) {
        if (!isSupported() || mesh.getIndexedLocators().isEmpty()) {
            return false;
        }

        ensureProgram();
        if (pipeline == null || resolvedBoneSamplerLocation == -1 || locatorDefinitionSamplerLocation == -1 || locatorCountLocation == -1) {
            return false;
        }

        ChaosGpuTexture resolvedBoneTexture = ChaosGpuBoneResolveDispatcher.resolveAndBind(mesh, localPoseData);
        if (resolvedBoneTexture == null) {
            return false;
        }

        MeshState state = CACHE.computeIfAbsent(mesh, ChaosGpuLocatorDataStorage::buildMeshState);
        CachedLocatorPose cached = state.cacheByPoseRef.get(localPoseData);
        if (cached == null) {
            cached = state.acquirePose(localPoseData);
            dispatchResolve(state, resolvedBoneTexture, cached);
        }

        ChaosGpu.executor().bindHost(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_LOCATORS, cached.texture()));
        return true;
    }

    public static void unbindSampler() {
        ChaosGpu.executor().bindHost(BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_LOCATORS, null));
    }

    private static void dispatchResolve(MeshState state, ChaosGpuTexture resolvedBoneTexture, CachedLocatorPose output) {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
        try (ChaosGpuComputePass pass = gpu.beginComputePass("ChaosGpuLocatorDataStorage.dispatchResolve")) {
            pass.setPipeline(pipeline);
            try {
                pass.bind(BINDINGS.clear()
                        .textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES, resolvedBoneTexture)
                        .textureBuffer(ChaosGpuLayout.UNIT_LOCATOR_DEFINITIONS, state.definitionTexture));
                pass.uniformInt(resolvedBoneSamplerLocation, ChaosGpuLayout.UNIT_BONE_POSES);
                pass.uniformInt(locatorDefinitionSamplerLocation, ChaosGpuLayout.UNIT_LOCATOR_DEFINITIONS);
                pass.uniformInt(locatorCountLocation, state.locatorCount);
                pass.bind(BINDINGS.clear().storage(0, output.buffer()));
                pass.dispatch(Math.max(1, (state.locatorCount + ChaosGpuLayout.WORKGROUP_LOCATOR_RESOLVE - 1) / ChaosGpuLayout.WORKGROUP_LOCATOR_RESOLVE), 1, 1);
                pass.barrier(ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.TEXTURE_FETCH);
            } finally {
                pass.bind(BINDINGS.clear()
                        .storage(0, null)
                        .textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES, null)
                        .textureBuffer(ChaosGpuLayout.UNIT_LOCATOR_DEFINITIONS, null));
            }
        } finally {
            gpu.restoreHostState(HOST_STATE);
        }
    }

    private static MeshState buildMeshState(ChaosGpuGeoMesh mesh) {
        float[] definitionData = new float[mesh.getIndexedLocators().size() * 8];
        for (int i = 0; i < mesh.getIndexedLocators().size(); i++) {
            ChaosGpuGeoMesh.IndexedLocator indexedLocator = mesh.getIndexedLocators().get(i);
            GeoLocator locator = indexedLocator.locator();
            int offset = i * 8;
            definitionData[offset] = indexedLocator.boneIndex();
            definitionData[offset + 1] = locator.getOffsetX();
            definitionData[offset + 2] = locator.getOffsetY();
            definitionData[offset + 3] = locator.getOffsetZ();
            definitionData[offset + 4] = locator.getRotX();
            definitionData[offset + 5] = locator.getRotY();
            definitionData[offset + 6] = locator.getRotZ();
            definitionData[offset + 7] = 0.0f;
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        FloatBuffer upload = DEFINITION_UPLOAD_BUFFER.get().prepare(definitionData);
        ChaosGpuBuffer definitionBuffer = gpu.createBuffer("ChaosGpuLocatorDataStorage.definition",
                MemoryUtil.memByteBuffer(upload), ChaosGpuBufferUsage.STATIC);
        ChaosGpuTexture definitionTexture = gpu.createTextureBuffer("ChaosGpuLocatorDataStorage.definition",
                definitionBuffer, ChaosGpuTextureBufferFormat.RGBA32F);
        return new MeshState(mesh.getIndexedLocators().size(), definitionBuffer, definitionTexture);
    }

    private static void ensureProgram() {
        if (pipeline != null) {
            return;
        }

        pipeline = ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.compute(
                "ChaosGpuLocatorDataStorage.locatorResolve", ChaosGpuShaderSource.resource(COMPUTE_SHADER)));
        resolvedBoneSamplerLocation = pipeline.uniform("ResolvedBoneSampler");
        locatorDefinitionSamplerLocation = pipeline.uniform("LocatorDefinitionSampler");
        locatorCountLocation = pipeline.uniform("LocatorCount");
    }

    private static final class MeshState implements AutoCloseable {
        private final int locatorCount;
        private final ChaosGpuBuffer definitionBuffer;
        private final ChaosGpuTexture definitionTexture;
        private final IdentityHashMap<Object, CachedLocatorPose> cacheByPoseRef = new IdentityHashMap<>();
        private final ArrayDeque<Object> cacheOrder = new ArrayDeque<>();

        private MeshState(int locatorCount, ChaosGpuBuffer definitionBuffer, ChaosGpuTexture definitionTexture) {
            this.locatorCount = locatorCount;
            this.definitionBuffer = definitionBuffer;
            this.definitionTexture = definitionTexture;
        }

        private CachedLocatorPose acquirePose(Object poseDataRef) {
            CachedLocatorPose cached = this.cacheByPoseRef.get(poseDataRef);
            if (cached != null) {
                return cached;
            }

            CachedLocatorPose pose;
            if (this.cacheOrder.size() >= MAX_CACHED_LOCATOR_POSES_PER_MESH) {
                Object oldestRef = this.cacheOrder.removeFirst();
                CachedLocatorPose oldest = this.cacheByPoseRef.remove(oldestRef);
                if (oldest != null) {
                    pose = oldest;
                } else {
                    pose = this.createPose();
                }
            } else {
                pose = this.createPose();
            }
            this.cacheByPoseRef.put(poseDataRef, pose);
            this.cacheOrder.addLast(poseDataRef);
            return pose;
        }

        private CachedLocatorPose createPose() {
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            long byteSize = (long) this.locatorCount * 16L * Float.BYTES;
            ChaosGpuBuffer buffer = gpu.createBuffer("ChaosGpuLocatorDataStorage.pose", byteSize, ChaosGpuBufferUsage.DYNAMIC);
            ChaosGpuTexture texture = gpu.createTextureBuffer("ChaosGpuLocatorDataStorage.pose", buffer, ChaosGpuTextureBufferFormat.RGBA32F);
            return new CachedLocatorPose(buffer, texture);
        }

        @Override
        public void close() {
            this.definitionBuffer.close();
            this.definitionTexture.close();
            for (CachedLocatorPose pose : this.cacheByPoseRef.values()) {
                pose.close();
            }
            this.cacheByPoseRef.clear();
            this.cacheOrder.clear();
        }
    }

    private record CachedLocatorPose(ChaosGpuBuffer buffer, ChaosGpuTexture texture) implements AutoCloseable {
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
}

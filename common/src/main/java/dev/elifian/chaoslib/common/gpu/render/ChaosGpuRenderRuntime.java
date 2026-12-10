package dev.elifian.chaoslib.common.gpu.render;

import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;

@ClientOnly
public final class ChaosGpuRenderRuntime {
    private ChaosGpuRenderRuntime() {
    }

    public static boolean isGpuPathSupported(BakedGeoModel model) {
        return model.properties().gpuPipeline() && isGpuPathSupported();
    }

    /**
     * Whether the dynamic Geo shader may draw now. Not under a shader pack, hosted or Iris/Oculus: the pack replaces the
     * host shader with programs that see only vertex attributes, while this one fetches bones and instances itself, so
     * models go through the normal buffers (GeoBufferPass) instead.
     */
    public static boolean isGpuPathSupported() {
        return ChaosGpuBoneDataStorage.isSupported() && ChaosGpuRuntimePolicy.isCoreGpuShaderSupported() && !ChaosShaderPackRendering.isShaderPackActive();
    }

    public static boolean isResolvedBoneBackendActive() {
        return ChaosGpuBoneResolveDispatcher.usesResolvedBackend();
    }

    public static boolean isInstancedWorldDrawSupported() {
        return ChaosGpuBoneDataStorage.isInstancingSupported();
    }

    public static boolean shouldFlushWorldStage(ChaosWorldRenderStage stage) {
        return stage == ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES;
    }

    public static void clearFrameCaches() {
        ChaosGpuPoseDataCache.clear();
        GeoModel.clearPoseCache();
    }
}

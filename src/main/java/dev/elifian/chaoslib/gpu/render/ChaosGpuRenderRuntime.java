package dev.elifian.chaoslib.gpu.render;

import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.compat.iris.IrisCompat;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.api.model.GeoModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@OnlyIn(Dist.CLIENT)
public final class ChaosGpuRenderRuntime {
    private ChaosGpuRenderRuntime() {
    }

    public static boolean isGpuPathSupported(BakedGeoModel model) {
        return model.properties().gpuPipeline() && isGpuPathSupported();
    }

    public static boolean isGpuPathSupported() {
        return ChaosGpuBoneDataStorage.isSupported()
                && ChaosGpuRuntimePolicy.isCoreGpuShaderSupported()
                && (!IrisCompat.isOculusShaderPackActive() || ChaosGpuRuntimePolicy.isShaderPackTransformFeedbackSupported());
    }

    public static boolean isResolvedBoneBackendActive() {
        return ChaosGpuBoneResolveDispatcher.usesResolvedBackend();
    }

    public static boolean isInstancedWorldDrawSupported() {
        return ChaosGpuBoneDataStorage.isInstancingSupported();
    }

    public static boolean isShaderPackPipelineActive() {
        return IrisCompat.isOculusShaderPackActive() && ChaosGpuRuntimePolicy.isShaderPackTransformFeedbackSupported();
    }

    public static boolean shouldFlushWorldStage(RenderLevelStageEvent.Stage stage) {
        return stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES;
    }

    public static void clearFrameCaches() {
        ChaosGpuPoseDataCache.clear();
        GeoModel.clearPoseCache();
    }
}

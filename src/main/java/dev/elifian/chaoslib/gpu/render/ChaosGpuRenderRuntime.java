package dev.elifian.chaoslib.gpu.render;

import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.compat.oculus.OculusCompat;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.api.model.GeoModel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;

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
                && (!OculusCompat.isOculusShaderPackActive() || ChaosGpuRuntimePolicy.isShaderPackTransformFeedbackSupported());
    }

    public static boolean isResolvedBoneBackendActive() {
        return ChaosGpuBoneResolveDispatcher.usesResolvedBackend();
    }

    public static boolean isInstancedWorldDrawSupported() {
        return ChaosGpuBoneDataStorage.isInstancingSupported();
    }

    public static boolean isShaderPackPipelineActive() {
        return OculusCompat.isOculusShaderPackActive() && ChaosGpuRuntimePolicy.isShaderPackTransformFeedbackSupported();
    }

    public static boolean shouldFlushWorldStage(RenderLevelStageEvent.Stage stage) {
        return stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES;
    }

    public static void clearFrameCaches() {
        ChaosGpuPoseDataCache.clear();
        GeoModel.clearPoseCache();
    }
}

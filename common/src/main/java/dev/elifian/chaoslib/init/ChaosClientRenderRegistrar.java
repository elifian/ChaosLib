package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.client.block.ChaosRetainedBlockZoneDebugRenderer;
import dev.elifian.chaoslib.client.multipart.GeoMultipartDebugRenderer;
import dev.elifian.chaoslib.engine.ChaosEngine;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.platform.Services;

public final class ChaosClientRenderRegistrar {
    private ChaosClientRenderRegistrar() {
    }

    public static void register() {
        Services.RENDER_EVENTS.registerWorldRenderStageListener(GeoMultipartDebugRenderer::onWorldRenderStage);
        ChaosGpuWorldLightVolumeStorage.registerLightUpdateListener();
        ChaosEngine.register();
        ChaosGpuWorldRenderDispatcher.register();
        Services.RENDER_EVENTS.registerWorldRenderStageListener(
                ChaosRetainedBlockZoneDebugRenderer::onWorldRenderStage);
    }
}

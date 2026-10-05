package dev.elifian.chaoslib.common.init;

import dev.elifian.chaoslib.common.client.block.ChaosRetainedBlockZoneDebugRenderer;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartDebugRenderer;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.platform.Services;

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

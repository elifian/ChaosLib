package dev.elifian.chaoslib.common.init;

import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.platform.ClientServices;
//#if MC < 26.3
import dev.elifian.chaoslib.common.client.hitbox.ChaosHitboxDebugRenderer;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartDebugRenderer;
//#endif

public final class ChaosClientRenderRegistrar {
    private ChaosClientRenderRegistrar() {
    }

    public static void register() {
//#if MC < 26.3
        ClientServices.RENDER_EVENTS.registerWorldRenderStageListener(GeoMultipartDebugRenderer::onWorldRenderStage);
//#endif
        ChaosGpuWorldLightVolumeStorage.registerLightUpdateListener();
        ChaosEngine.register();
        ChaosGpuWorldRenderDispatcher.register();
//#if MC < 26.3
        ClientServices.RENDER_EVENTS.registerWorldRenderStageListener(ChaosHitboxDebugRenderer::onWorldRenderStage);
//#endif
    }
}

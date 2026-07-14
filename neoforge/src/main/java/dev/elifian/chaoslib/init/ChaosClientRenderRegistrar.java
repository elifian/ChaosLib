package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.client.multipart.GeoMultipartDebugRenderer;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.platform.Services;
import net.neoforged.bus.api.IEventBus;

/**
 * Wires ChaosLib's runtime render hooks on the Forge game event bus: the GPU world render dispatcher (the
 * batched flush), the world light-volume updates and the multipart debug renderer.
 */
public final class ChaosClientRenderRegistrar {
    private ChaosClientRenderRegistrar() {
    }

    public static void register(IEventBus modEventBus) {
        Services.RENDER_EVENTS.registerWorldRenderStageListener(GeoMultipartDebugRenderer::onWorldRenderStage);
        ChaosGpuWorldLightVolumeStorage.registerLightUpdateListener();
        ChaosGpuWorldRenderDispatcher.register();
    }
}

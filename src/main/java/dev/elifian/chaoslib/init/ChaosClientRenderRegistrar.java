package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.client.multipart.GeoMultipartDebugRenderer;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Wires ChaosLib's runtime render hooks on the Forge game event bus: the GPU world render dispatcher (the
 * batched flush), the world light-volume updates and the multipart debug renderer.
 */
public final class ChaosClientRenderRegistrar {
    private ChaosClientRenderRegistrar() {
    }

    public static void register(IEventBus modEventBus) {
        MinecraftForge.EVENT_BUS.addListener(GeoMultipartDebugRenderer::onRenderLevelStage);
        ChaosGpuWorldLightVolumeStorage.registerLightUpdateListener();
        ChaosGpuWorldRenderDispatcher.register();
    }
}

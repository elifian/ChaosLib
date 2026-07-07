package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.gpu.shader.ChaosGuiShaderManager;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Registers every ChaosLib core shader on {@link RegisterShadersEvent}: the geo/instancing GPU pipeline
 * shaders and the GUI-side shaders. Kept separate from the rest of the client wiring so shader concerns
 * live in one place.
 */
public final class ChaosShaderRegistrar {
    private ChaosShaderRegistrar() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ChaosShaderRegistrar::onRegisterShaders);
    }

    private static void onRegisterShaders(RegisterShadersEvent event) {
        ChaosGpuRuntimePolicy.initialize();
        ChaosGpuShaderManager.registerShaders(event);
        ChaosGuiShaderManager.registerShaders(event);
    }
}

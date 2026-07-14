package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.gpu.shader.ChaosGuiShaderManager;
import dev.elifian.chaoslib.platform.render.ChaosShaderRegistry;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.bus.api.IEventBus;

import java.io.IOException;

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
        ChaosShaderRegistry registry = (id, vertexFormat, onLoaded) -> {
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(), id, vertexFormat), onLoaded::accept);
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to register ChaosLib shader " + id, exception);
            }
        };

        ChaosGpuShaderManager.registerShaders(registry);
        ChaosGuiShaderManager.registerShaders(registry);
    }
}

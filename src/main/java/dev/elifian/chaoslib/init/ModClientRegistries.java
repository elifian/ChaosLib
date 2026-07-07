package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.compat.embeddium.ChaosEmbeddiumCompatBootstrap;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.model.baked.StaticGeoModelAutoDiscovery;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Thin client bootstrap: loads client config and discovers static models, then delegates the actual
 * registration to focused registrars (shaders, client resources, render hooks) and optional mod compat.
 */
public final class ModClientRegistries {
    private ModClientRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        ChaosLibClientConfig.load();
        StaticGeoModelAutoDiscovery.ensureDiscovered();

        ChaosShaderRegistrar.register(modEventBus);
        ChaosClientResourceRegistrar.register(modEventBus);
        ChaosClientRenderRegistrar.register(modEventBus);

        ChaosEmbeddiumCompatBootstrap.registerIfAvailable(modEventBus);
    }
}

package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumCompatBootstrap;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumDebugOverlay;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.model.baked.StaticGeoModelAutoDiscovery;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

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

        ChaosSodiumCompatBootstrap.registerIfAvailable();
        modEventBus.addListener(ModClientRegistries::onRegisterGuiLayers);
    }

    private static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.DEBUG_OVERLAY, ChaosLib.id("debug_overlay"),
                ChaosSodiumDebugOverlay::renderOverlay);
    }
}

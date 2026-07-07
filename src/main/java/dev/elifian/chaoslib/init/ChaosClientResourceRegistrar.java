package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.client.model.baked.StaticGeoGeometryLoader;
import dev.elifian.chaoslib.client.resource.ChaosLibClientResourceReloader;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Registers ChaosLib's client resource pipeline: the geo model geometry loader and the resource reload
 * listener that rebuilds caches when resource packs change.
 */
public final class ChaosClientResourceRegistrar {
    public static final String GEO_MODEL_LOADER_ID = "geo_model";

    private ChaosClientResourceRegistrar() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ChaosClientResourceRegistrar::onRegisterGeometryLoaders);
        modEventBus.addListener(ChaosClientResourceRegistrar::onRegisterReloadListeners);
    }

    private static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(GEO_MODEL_LOADER_ID, StaticGeoGeometryLoader.INSTANCE);
    }

    private static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(ChaosLibClientResourceReloader.INSTANCE);
    }
}

package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.client.model.baked.fabric.FabricStaticGeoModelPlugin;
import dev.elifian.chaoslib.init.ChaosLibBootstrap;
import net.fabricmc.api.ClientModInitializer;

public final class ChaosLibFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricStaticGeoModelPlugin.register();
        ChaosLibBootstrap.initClient();
    }
}

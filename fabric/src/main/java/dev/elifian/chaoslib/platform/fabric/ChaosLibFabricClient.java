package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.init.ChaosLibBootstrap;
import net.fabricmc.api.ClientModInitializer;

public final class ChaosLibFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ChaosLibBootstrap.initClient();
    }
}

package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.init.ChaosLibBootstrap;
import net.fabricmc.api.ClientModInitializer;

public final class ChaosLibFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
//#if MC >= 26.3
        //$$ FabricClientLifecycle.bind();
//#endif
        ChaosLibBootstrap.initClient();
    }
}

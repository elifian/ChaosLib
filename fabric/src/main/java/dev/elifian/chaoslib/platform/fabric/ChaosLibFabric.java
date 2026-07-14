package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.init.ChaosExampleRegistrations;
import dev.elifian.chaoslib.init.ChaosLibBootstrap;
import net.fabricmc.api.ModInitializer;

public final class ChaosLibFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ChaosLibBootstrap.init();
        ChaosExampleRegistrations.publish();
    }
}

package dev.elifian.chaoslib.compat.sodium;

import dev.elifian.chaoslib.config.ChaosLibClientConfig;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.neoforged.bus.api.IEventBus;

@ClientOnly
public final class ChaosSodiumCompat {
    private ChaosSodiumCompat() {
    }

    public static void register(IEventBus modEventBus) {
        ChaosLibClientConfig.load();
        ChaosSodiumDebugOverlay.register(modEventBus);
    }
}

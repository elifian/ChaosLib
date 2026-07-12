package dev.elifian.chaoslib.compat.sodium;

import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;

@OnlyIn(Dist.CLIENT)
public final class ChaosSodiumCompat {
    private ChaosSodiumCompat() {
    }

    public static void register(IEventBus modEventBus) {
        ChaosLibClientConfig.load();
        ChaosSodiumDebugOverlay.register(modEventBus);
    }
}

package dev.elifian.chaoslib.compat.sodium;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.ModList;
import net.neoforged.bus.api.IEventBus;

@OnlyIn(Dist.CLIENT)
public final class ChaosSodiumCompatBootstrap {
    private ChaosSodiumCompatBootstrap() {
    }

    public static void registerIfAvailable(IEventBus modEventBus) {
        if (!ModList.get().isLoaded("sodium")) {
            return;
        }

        ChaosSodiumCompat.register(modEventBus);
    }
}

package dev.elifian.chaoslib.compat.sodium;


import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.Services;
import net.neoforged.bus.api.IEventBus;

@ClientOnly
public final class ChaosSodiumCompatBootstrap {
    private ChaosSodiumCompatBootstrap() {
    }

    public static void registerIfAvailable(IEventBus modEventBus) {
        if (!Services.PLATFORM.isModLoaded("sodium")) {
            return;
        }

        ChaosSodiumCompat.register(modEventBus);
    }
}

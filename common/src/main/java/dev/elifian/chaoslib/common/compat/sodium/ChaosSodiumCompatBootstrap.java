package dev.elifian.chaoslib.common.compat.sodium;


import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;

@ClientOnly
public final class ChaosSodiumCompatBootstrap {
    private ChaosSodiumCompatBootstrap() {
    }

    public static void registerIfAvailable() {
        if (!Services.PLATFORM.isModLoaded("sodium")) {
            return;
        }

        ChaosSodiumCompat.register();
    }
}

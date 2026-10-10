package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosSodiumCompat {
    private ChaosSodiumCompat() {
    }

    public static void register() {
        ChaosLibClientConfig.load();
    }
}

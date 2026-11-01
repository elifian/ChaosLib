//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.fallenlib;

import dev.elifian.chaoslib.common.platform.Services;

public final class FallenLibCompat {

    private FallenLibCompat() {
    }

    public static void registerIfAvailable() {
        if (!Services.PLATFORM.isModLoaded("fallenlib")) return;
        FallenLibSecondaryWorld.install();
    }
}

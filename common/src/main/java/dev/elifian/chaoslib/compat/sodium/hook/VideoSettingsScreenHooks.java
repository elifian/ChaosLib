//#if MC >= 1.21.1
package dev.elifian.chaoslib.compat.sodium.hook;

import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.caffeinemc.mods.sodium.client.gui.widgets.PageListWidget;
import net.caffeinemc.mods.sodium.client.util.Dim2i;
import net.minecraft.client.gui.screens.Screen;

/** Entry points used by the Sodium video settings mixin, so every injection stays a single call. */
@ClientOnly
public final class VideoSettingsScreenHooks {
    private static final int RIGHT_MARGIN = 5;

    private VideoSettingsScreenHooks() {
    }

    /** The screen bounds Sodium's video settings screen should use, wide layout included. */
    public record ScreenDimensions(Dim2i dim, boolean insetX, boolean insetY) {
    }

    public static ScreenDimensions updateScreenDimensions(Screen screen, Dim2i dim, boolean insetX, boolean insetY) {
        if (!enabled()) {
            return new ScreenDimensions(dim, insetX, insetY);
        }

        return new ScreenDimensions(new Dim2i(0, 0, screen.width, screen.height), false, false);
    }

    public static int widenOptionList(int original, Screen screen, PageListWidget pageList) {
        if (!enabled()) {
            return original;
        }

        int available = screen.width - pageList.getLimitX() - RIGHT_MARGIN;
        return Math.max(original, available);
    }

    public static int alwaysReserveActionButtonRow(int original) {
        return enabled() ? Integer.MAX_VALUE / 2 : original;
    }

    private static boolean enabled() {
        return ChaosLibClientConfig.additional().wideSodiumVideoSettings;
    }
}
//#endif

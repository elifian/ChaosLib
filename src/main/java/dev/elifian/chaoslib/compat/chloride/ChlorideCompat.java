package dev.elifian.chaoslib.compat.chloride;

import net.minecraft.client.MinecraftClient;
import net.minecraftforge.fml.ModList;

public final class ChlorideCompat {
    private static Boolean chlorideLoaded;

    private ChlorideCompat() {
    }

    public static boolean isChlorideLoaded() {
        Boolean cached = chlorideLoaded;
        if (cached != null) {
            return cached;
        }

        boolean loaded = ModList.get().isLoaded("chloride");
        chlorideLoaded = loaded;
        return loaded;
    }

    public static int resolveTopLeftFpsHudOffset(MinecraftClient client) {
        if (!isChlorideLoaded()) {
            return 0;
        }

        return ChlorideBridge.resolveTopLeftFpsHudOffset(client);
    }
}

package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
//#if MC >= 1.21.1
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
//#else
//$$ import me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer;
//#endif

@ClientOnly
public final class ChaosSodiumVisibility {
    private static final boolean LOADED =
            Services.PLATFORM.isModLoaded("sodium") || Services.PLATFORM.isModLoaded("embeddium");

    private ChaosSodiumVisibility() {
    }

    public static boolean isAvailable() {
        return LOADED && Bridge.renderer() != null;
    }

    public static boolean isBoxVisible(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (!LOADED) {
            return true;
        }
        return Bridge.isBoxVisible(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static final class Bridge {
        private static SodiumWorldRenderer renderer() {
            return SodiumWorldRenderer.instanceNullable();
        }

        private static boolean isBoxVisible(
                double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
            return renderer == null || renderer.isBoxVisible(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }
}

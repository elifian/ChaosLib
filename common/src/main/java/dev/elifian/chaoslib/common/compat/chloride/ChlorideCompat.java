//#file-if MC < 26.3
//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.common.compat.chloride;
//$$
//$$ import dev.elifian.chaoslib.common.platform.Services;
//$$ import net.minecraft.client.Minecraft;
//$$
//$$ public final class ChlorideCompat {
    //$$ private static Boolean chlorideLoaded;
//$$
    //$$ private ChlorideCompat() {
    //$$ }
//$$
    //$$ public static boolean isChlorideLoaded() {
        //$$ Boolean cached = chlorideLoaded;
        //$$ if (cached != null) return cached;
//$$
        //$$ boolean loaded = Services.PLATFORM.isModLoaded("chloride");
        //$$ chlorideLoaded = loaded;
        //$$ return loaded;
    //$$ }
//$$
    //$$ public static int resolveTopLeftFpsHudOffset(Minecraft client) {
        //$$ if (!isChlorideLoaded()) return 0;
//$$
        //$$ return ChlorideBridge.resolveTopLeftFpsHudOffset(client);
    //$$ }
//$$ }
//#endif

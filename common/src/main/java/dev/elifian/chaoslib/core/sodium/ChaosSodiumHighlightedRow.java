//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.platform.ClientOnly;
//$$ import java.util.Set;
//$$ import java.util.concurrent.ConcurrentHashMap;
//$$ import net.caffeinemc.mods.sodium.client.gui.ColorTheme;
//$$ import net.caffeinemc.mods.sodium.client.gui.Dimensioned;
//$$ import net.minecraft.client.gui.GuiGraphics;
//$$ import net.minecraft.resources.ResourceLocation;
//$$
//$$ @ClientOnly
//$$ public final class ChaosSodiumHighlightedRow {
    //$$ private static final Set<ResourceLocation> HIGHLIGHTED = ConcurrentHashMap.newKeySet();
    //$$ private static final int HIGHLIGHT_ALPHA = 0x30000000;
    //$$ private static final int ACCENT_WIDTH = 2;
    //$$ private static final int RGB = 0x00FFFFFF;
    //$$ private static final int OPAQUE = 0xFF000000;
//$$
    //$$ private ChaosSodiumHighlightedRow() {
    //$$ }
//$$
    //$$ public static void highlight(ResourceLocation optionId) {
        //$$ HIGHLIGHTED.add(optionId);
    //$$ }
//$$
    //$$ public static boolean isHighlighted(ResourceLocation optionId) {
        //$$ return HIGHLIGHTED.contains(optionId);
    //$$ }
//$$
    //$$ public static void draw(GuiGraphics graphics, Dimensioned row, ColorTheme theme) {
        //$$ graphics.fill(row.getX(), row.getY(), row.getLimitX(), row.getLimitY(), theme.theme & RGB | HIGHLIGHT_ALPHA);
        //$$ graphics.fill(row.getX(), row.getY(), row.getX() + ACCENT_WIDTH, row.getLimitY(), theme.theme | OPAQUE);
    //$$ }
//$$ }
//#endif

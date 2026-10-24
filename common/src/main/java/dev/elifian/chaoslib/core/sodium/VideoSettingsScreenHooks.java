//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.platform.ClientOnly;
//$$ import dev.elifian.chaoslib.core.config.ChaosCoreConfig;
//$$ import net.caffeinemc.mods.sodium.client.gui.options.control.AbstractScrollable;
//$$ import net.caffeinemc.mods.sodium.client.gui.widgets.PageListWidget;
//$$ import net.caffeinemc.mods.sodium.client.gui.widgets.ScrollbarWidget;
//$$ import net.caffeinemc.mods.sodium.client.util.Dim2i;
//$$ import net.minecraft.client.gui.screens.Screen;
//$$
//$$ @ClientOnly
//$$ public final class VideoSettingsScreenHooks {
    //$$ private static final int RIGHT_MARGIN = 5;
    //$$ private static final int NOT_REMEMBERED = -1;
//$$
    //$$ private static int rememberedScroll = NOT_REMEMBERED;
//$$
    //$$ private VideoSettingsScreenHooks() {
    //$$ }
//$$
    //$$ public record ScreenDimensions(Dim2i dim, boolean insetX, boolean insetY) {
    //$$ }
//$$
    //$$ public static ScreenDimensions updateScreenDimensions(Screen screen, Dim2i dim, boolean insetX, boolean insetY) {
        //$$ if (!enabled()) return new ScreenDimensions(dim, insetX, insetY);
//$$
        //$$ return new ScreenDimensions(new Dim2i(0, 0, screen.width, screen.height), false, false);
    //$$ }
//$$
    //$$ public static int widenOptionList(int original, Screen screen, PageListWidget pageList) {
        //$$ if (!enabled()) return original;
//$$
        //$$ int available = screen.width - pageList.getLimitX() - RIGHT_MARGIN;
        //$$ return Math.max(original, available);
    //$$ }
//$$
    //$$ public static int alwaysReserveActionButtonRow(int original) {
        //$$ return enabled() ? Integer.MAX_VALUE / 2 : original;
    //$$ }
//$$
    //$$ public static void rememberScroll(AbstractScrollable optionList) {
        //$$ if (optionList != null) rememberedScroll = optionList.getScrollAmount();
    //$$ }
//$$
    //$$ public static void restoreScroll(ScrollbarWidget scrollbar) {
        //$$ if (rememberedScroll != NOT_REMEMBERED && ChaosCoreConfig.get().additional.rememberSodiumScrollPosition) {
            //$$ scrollbar.scrollTo(rememberedScroll);
        //$$ }
    //$$ }
//$$
    //$$ private static boolean enabled() {
        //$$ return ChaosCoreConfig.get().additional.wideSodiumVideoSettings;
    //$$ }
//$$ }
//#endif

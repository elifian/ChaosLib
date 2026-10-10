//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.fabric.compat.sodium.hook;
//$$
//$$ import dev.elifian.chaoslib.fabric.compat.sodium.FabricSodiumOptions;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
//$$
//$$ import java.util.List;
//$$
//$$ /** Entry points used by the Sodium 0.5 options GUI mixin, so every injection stays a single call. */
//$$ public final class SodiumOptionsGuiHooks {
    //$$ private SodiumOptionsGuiHooks() {
    //$$ }
//$$
    //$$ public static void addChaosLibPages(List<OptionPage> pages) {
        //$$ pages.addAll(FabricSodiumOptions.createPages());
    //$$ }
//$$ }
//#endif

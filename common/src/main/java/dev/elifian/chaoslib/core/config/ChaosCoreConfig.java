//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.config;
//$$
//$$ import dev.elifian.chaoslib.common.platform.ClientOnly;
//$$ import net.minecraft.client.Minecraft;
//$$
//$$ @ClientOnly
//$$ public final class ChaosCoreConfig {
    //$$ private static ChaosJson5Config<ChaosCoreOptions> file;
    //$$ private static ChaosCoreOptions options;
//$$
    //$$ private ChaosCoreConfig() {
    //$$ }
//$$
    //$$ public static ChaosCoreOptions get() {
        //$$ if (options == null) {
            //$$ file = new ChaosJson5Config<>(Minecraft.getInstance().gameDirectory.toPath().resolve("config/chaoslib"), "chaoslib-core", "ChaosLib Core settings.", ChaosCoreOptions.class, ChaosCoreOptions::new);
            //$$ options = file.load();
            //$$ if (options.additional == null) options.additional = new ChaosAdditionalOptions();
            //$$ file.save(options);
        //$$ }
        //$$ return options;
    //$$ }
//$$
    //$$ public static void save() {
        //$$ file.save(get());
    //$$ }
//$$ }
//#endif

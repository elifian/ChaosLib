//#file-if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.config;
//$$
//$$ import dev.elifian.chaoslib.common.platform.ClientOnly;
//$$ import java.util.List;
//$$ import java.util.function.BiConsumer;
//$$ import java.util.function.Predicate;
//$$ import net.minecraft.network.chat.Component;
//$$
//$$ /** The settings ChaosLib Core owns, saved by {@link ChaosCoreConfig#save()}. */
//$$ @ClientOnly
//$$ public final class ChaosCoreSettings {
    //$$ private ChaosCoreSettings() {
    //$$ }
//$$
    //$$ public static ChaosSetting.Page<ChaosAdditionalOptions> additionalPage() {
        //$$ List<ChaosSetting<ChaosAdditionalOptions>> settings = List.of(
                //$$ toggle("wide_sodium_video_settings", options -> options.wideSodiumVideoSettings, (options, value) -> options.wideSodiumVideoSettings = value),
                //$$ toggle("remember_sodium_scroll_position", options -> options.rememberSodiumScrollPosition, (options, value) -> options.rememberSodiumScrollPosition = value));
        //$$ return new ChaosSetting.Page<>("additional", Component.translatable("chaoslib.config.additional.title"), List.of(new ChaosSetting.Group<>("additional", null, settings)));
    //$$ }
//$$
    //$$ private static ChaosSetting.Toggle<ChaosAdditionalOptions> toggle(String key, Predicate<ChaosAdditionalOptions> get, BiConsumer<ChaosAdditionalOptions, Boolean> set) {
        //$$ String langKey = "chaoslib.config.additional." + key;
        //$$ return new ChaosSetting.Toggle<>("additional/" + key, Component.translatable(langKey), Component.translatable(langKey + ".tooltip"), ChaosSettingImpact.LOW, true, false, get, set);
    //$$ }
//$$ }

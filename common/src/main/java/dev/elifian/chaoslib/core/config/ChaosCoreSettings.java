package dev.elifian.chaoslib.core.config;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;

/** The settings ChaosLib Core owns, saved by {@link ChaosCoreConfig#save()}. */
@ClientOnly
public final class ChaosCoreSettings {
    private ChaosCoreSettings() {
    }

    public static ChaosSetting.Page<ChaosCoreOptions> shaderPage() {
        List<ChaosSetting<ChaosCoreOptions>> settings = List.of(toggle("shaders", "compile_helpers", ChaosSettingImpact.MEDIUM, options -> options.shaderCompileHelpers, (options, value) -> options.shaderCompileHelpers = value));
        return new ChaosSetting.Page<>("shaders", Component.translatable("chaoslib.config.shaders.title"), List.of(new ChaosSetting.Group<>("shaders", null, settings)));
    }

    private static <D> ChaosSetting.Toggle<D> toggle(String page, String key, ChaosSettingImpact impact, Predicate<D> get, BiConsumer<D, Boolean> set) {
        String langKey = "chaoslib.config." + page + "." + key;
        return new ChaosSetting.Toggle<>(page + "/" + key, Component.translatable(langKey), Component.translatable(langKey + ".tooltip"), impact, true, false, get, set);
    }
//#if MC >= 1.21.1
//$$
    //$$ public static ChaosSetting.Page<ChaosAdditionalOptions> additionalPage() {
        //$$ List<ChaosSetting<ChaosAdditionalOptions>> settings = List.of(
                //$$ toggle("additional", "wide_sodium_video_settings", ChaosSettingImpact.LOW, options -> options.wideSodiumVideoSettings, (options, value) -> options.wideSodiumVideoSettings = value),
                //$$ toggle("additional", "remember_sodium_scroll_position", ChaosSettingImpact.LOW, options -> options.rememberSodiumScrollPosition, (options, value) -> options.rememberSodiumScrollPosition = value));
        //$$ return new ChaosSetting.Page<>("additional", Component.translatable("chaoslib.config.additional.title"), List.of(new ChaosSetting.Group<>("additional", null, settings)));
    //$$ }
//#endif
}

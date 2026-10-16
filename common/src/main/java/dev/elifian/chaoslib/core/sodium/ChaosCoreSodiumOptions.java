//#if MC >= 1.21.1
package dev.elifian.chaoslib.core.sodium;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosAdditionalOptions;
import dev.elifian.chaoslib.core.config.ChaosCoreConfig;
import dev.elifian.chaoslib.core.config.ChaosCoreOptions;
import dev.elifian.chaoslib.core.config.ChaosGraphicsApi;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.EnumOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@ClientOnly
public final class ChaosCoreSodiumOptions {
    private static final ResourceLocation GRAPHICS_API_ID =
            ResourceLocation.fromNamespaceAndPath("chaoslib", "rendering/graphics_api");
    private static final ResourceLocation WIDE_VIDEO_SETTINGS_ID =
            ResourceLocation.fromNamespaceAndPath("chaoslib", "additional/wide_sodium_video_settings");
    private static final ResourceLocation REMEMBER_SCROLL_POSITION_ID =
            ResourceLocation.fromNamespaceAndPath("chaoslib", "additional/remember_sodium_scroll_position");

    private ChaosCoreSodiumOptions() {
    }

    public static EnumOptionBuilder<ChaosGraphicsApi> graphicsApi(ConfigBuilder builder) {
        ChaosCoreOptions options = ChaosCoreConfig.get();
        ChaosSodiumHighlightedRow.highlight(GRAPHICS_API_ID);
        return builder.createEnumOption(GRAPHICS_API_ID, ChaosGraphicsApi.class)
                .setName(Component.translatable("chaoslib.config.option.graphics_api"))
                .setTooltip(Component.translatable("chaoslib.config.option.graphics_api.tooltip"))
                .setElementNameProvider(ChaosGraphicsApi::displayText)
                .setDefaultValue(ChaosCoreOptions.DEFAULT_GRAPHICS_API)
                .setBinding(value -> options.graphicsApi = value, () -> options.graphicsApi)
                .setStorageHandler(ChaosCoreConfig::save)
                .setImpact(OptionImpact.MEDIUM);
    }

    public static OptionPageBuilder additionalPage(ConfigBuilder builder) {
        ChaosAdditionalOptions options = ChaosCoreConfig.get().additional;
        return builder.createOptionPage()
                .setName(Component.translatable("chaoslib.config.additional.title"))
                .addOptionGroup(builder.createOptionGroup()
                        .addOption(builder.createBooleanOption(WIDE_VIDEO_SETTINGS_ID)
                                .setName(Component.translatable(
                                        "chaoslib.config.additional.wide_sodium_video_settings"))
                                .setTooltip(Component.translatable(
                                        "chaoslib.config.additional.wide_sodium_video_settings.tooltip"))
                                .setDefaultValue(true)
                                .setBinding(value -> options.wideSodiumVideoSettings = value,
                                        () -> options.wideSodiumVideoSettings)
                                .setStorageHandler(ChaosCoreConfig::save)
                                .setImpact(OptionImpact.LOW))
                        .addOption(builder.createBooleanOption(REMEMBER_SCROLL_POSITION_ID)
                                .setName(Component.translatable(
                                        "chaoslib.config.additional.remember_sodium_scroll_position"))
                                .setTooltip(Component.translatable(
                                        "chaoslib.config.additional.remember_sodium_scroll_position.tooltip"))
                                .setDefaultValue(true)
                                .setBinding(value -> options.rememberSodiumScrollPosition = value,
                                        () -> options.rememberSodiumScrollPosition)
                                .setStorageHandler(ChaosCoreConfig::save)
                                .setImpact(OptionImpact.LOW)));
    }
}
//#endif

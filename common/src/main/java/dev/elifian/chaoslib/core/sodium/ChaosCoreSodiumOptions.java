//#file-if MC >= 1.21.1
package dev.elifian.chaoslib.core.sodium;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosCoreConfig;
import dev.elifian.chaoslib.core.config.ChaosCoreSettings;
import dev.elifian.chaoslib.core.config.ChaosSetting;
import dev.elifian.chaoslib.core.config.ChaosSettingImpact;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.BooleanOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.EnumOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Builds Sodium 0.8 option pages from {@link ChaosSetting} declarations. */
@ClientOnly
public final class ChaosCoreSodiumOptions {
    private static final String NAMESPACE = "chaoslib";

    private ChaosCoreSodiumOptions() {
    }

    public static OptionPageBuilder additionalPage(ConfigBuilder builder) {
        return page(builder, ChaosCoreSettings.additionalPage(), ChaosCoreConfig.get().additional, ChaosCoreConfig::save);
    }

    public static OptionPageBuilder shaderPage(ConfigBuilder builder) {
        return page(builder, ChaosCoreSettings.shaderPage(), ChaosCoreConfig.get(), ChaosCoreConfig::save);
    }

    /** Binds every setting of {@code page} to {@code data}; Sodium calls {@code save} after it wrote changed values. */
    public static <D> OptionPageBuilder page(ConfigBuilder builder, ChaosSetting.Page<D> page, D data, Runnable save) {
        OptionPageBuilder pageBuilder = builder.createOptionPage().setName(page.title());
        for (ChaosSetting.Group<D> group : page.groups()) {
            OptionGroupBuilder groupBuilder = builder.createOptionGroup();
            if (group.name() != null) groupBuilder.setName(group.name());
            for (ChaosSetting<D> setting : group.settings()) groupBuilder.addOption(option(builder, setting, data, save));
            pageBuilder.addOptionGroup(groupBuilder);
        }
        return pageBuilder;
    }

    private static <D> OptionBuilder option(ConfigBuilder builder, ChaosSetting<D> setting, D data, Runnable save) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(NAMESPACE, setting.path());
        return switch (setting) {
            case ChaosSetting.Toggle<D> toggle -> toggle(builder, id, toggle, data, save);
            case ChaosSetting.Whole<D> whole -> builder.createIntegerOption(id)
                    .setName(whole.name())
                    .setTooltip(whole.tooltip())
                    .setDefaultValue(whole.defaultValue())
                    .setRange(whole.min(), whole.max(), whole.step())
                    .setValueFormatter(whole.format()::apply)
                    .setBinding(value -> whole.set().accept(data, value), () -> whole.get().applyAsInt(data))
                    .setStorageHandler(save::run)
                    .setImpact(impact(whole.impact()));
            case ChaosSetting.Choice<D, ?> choice -> choice(builder, id, choice, data, save);
            case ChaosSetting.Link<D> link -> builder.createExternalButtonOption(id)
                    .setName(link.name())
                    .setTooltip(link.tooltip())
                    .setScreenConsumer(parent -> Minecraft.getInstance().setScreen(link.open().apply(parent)));
        };
    }

    private static <D> BooleanOptionBuilder toggle(ConfigBuilder builder, ResourceLocation id, ChaosSetting.Toggle<D> toggle, D data, Runnable save) {
        BooleanOptionBuilder option = builder.createBooleanOption(id)
                .setName(toggle.name())
                .setTooltip(toggle.tooltip())
                .setDefaultValue(toggle.defaultValue())
                .setBinding(value -> toggle.set().accept(data, value), () -> toggle.get().test(data))
                .setStorageHandler(save::run)
                .setImpact(impact(toggle.impact()));
        if (toggle.reloadsRenderer()) option.setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE);
        return option;
    }

    private static <D, E extends Enum<E>> EnumOptionBuilder<E> choice(ConfigBuilder builder, ResourceLocation id, ChaosSetting.Choice<D, E> choice, D data, Runnable save) {
        EnumOptionBuilder<E> option = builder.createEnumOption(id, choice.type())
                .setName(choice.name())
                .setTooltip(choice.tooltip())
                .setElementNameProvider(choice.format())
                .setDefaultValue(choice.defaultValue())
                .setBinding(value -> choice.set().accept(data, value), () -> choice.get().apply(data))
                .setStorageHandler(save::run)
                .setEnabled(choice.enabled())
                .setImpact(impact(choice.impact()));
        if (choice.reloadsRenderer()) option.setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE);
        return option;
    }

    private static OptionImpact impact(ChaosSettingImpact impact) {
        return switch (impact) {
            case LOW -> OptionImpact.LOW;
            case MEDIUM -> OptionImpact.MEDIUM;
            case HIGH -> OptionImpact.HIGH;
        };
    }
}

//#file-if MC < 1.21.1
package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosSetting;
import dev.elifian.chaoslib.core.config.ChaosSettingImpact;
import java.util.function.UnaryOperator;
import me.jellysquid.mods.sodium.client.gui.options.Option;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import net.minecraft.network.chat.Component;

/** Builds Sodium 0.5 and Embeddium options, which share one API, from {@link ChaosSetting} declarations. */
@ClientOnly
public final class ChaosSodiumLegacyOptions {
    private ChaosSodiumLegacyOptions() {
    }

    /** {@code identify} adds what only one of the two APIs knows, such as Embeddium's option ids, before the option is built. */
    public static Option<?> option(ChaosSetting<ChaosLibClientOptions> setting, ChaosSodiumOptionsStorage storage, UnaryOperator<OptionImpl.Builder<ChaosLibClientOptions, ?>> identify) {
        if (setting instanceof ChaosSetting.Toggle<ChaosLibClientOptions> toggle) {
            OptionImpl.Builder<ChaosLibClientOptions, Boolean> builder = builder(Boolean.class, storage, setting, toggle.impact(), toggle.reloadsRenderer())
                    .setBinding(toggle.set(), toggle.get()::test)
                    .setControl(TickBoxControl::new);
            return identify.apply(builder).build();
        }
        if (setting instanceof ChaosSetting.Whole<ChaosLibClientOptions> whole) {
            OptionImpl.Builder<ChaosLibClientOptions, Integer> builder = builder(Integer.class, storage, setting, whole.impact(), false)
                    .setBinding(whole.set()::accept, whole.get()::applyAsInt)
                    .setControl(option -> new SliderControl(option, whole.min(), whole.max(), whole.step(), whole.format()::apply));
            return identify.apply(builder).build();
        }
        if (setting instanceof ChaosSetting.Choice<ChaosLibClientOptions, ?> choice) return identify.apply(choiceBuilder(choice, storage)).build();
        ChaosSetting.Link<ChaosLibClientOptions> link = (ChaosSetting.Link<ChaosLibClientOptions>) setting;
        return new ChaosSodiumScreenButtonOption(link.name(), link.tooltip(), storage, link.open());
    }

    private static <E extends Enum<E>> OptionImpl.Builder<ChaosLibClientOptions, E> choiceBuilder(ChaosSetting.Choice<ChaosLibClientOptions, E> choice, ChaosSodiumOptionsStorage storage) {
        E[] values = choice.type().getEnumConstants();
        Component[] names = new Component[values.length];
        for (int i = 0; i < values.length; i++) names[i] = choice.format().apply(values[i]);
        return builder(choice.type(), storage, choice, choice.impact(), choice.reloadsRenderer())
                .setBinding(choice.set(), choice.get())
                .setControl(option -> new CyclingControl<>(option, choice.type(), names))
                .setEnabled(choice.enabled());
    }

    private static <T> OptionImpl.Builder<ChaosLibClientOptions, T> builder(Class<T> type, ChaosSodiumOptionsStorage storage, ChaosSetting<ChaosLibClientOptions> setting, ChaosSettingImpact impact, boolean reloadsRenderer) {
        OptionImpl.Builder<ChaosLibClientOptions, T> builder = OptionImpl.createBuilder(type, storage)
                .setName(setting.name())
                .setTooltip(setting.tooltip())
                .setImpact(impact(impact));
        return reloadsRenderer ? builder.setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE) : builder;
    }

    private static OptionImpact impact(ChaosSettingImpact impact) {
        return switch (impact) {
            case LOW -> OptionImpact.LOW;
            case MEDIUM -> OptionImpact.MEDIUM;
            case HIGH -> OptionImpact.HIGH;
        };
    }
}

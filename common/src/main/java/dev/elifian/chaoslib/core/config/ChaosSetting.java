package dev.elifian.chaoslib.core.config;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * One setting over the options object {@code D}, declared once for every screen that shows it: each Sodium settings API and
 * ChaosLib's own settings screen build their rows from it.
 */
public sealed interface ChaosSetting<D> {
    /** Id path in the chaoslib namespace, as Sodium 0.8 knows the option. */
    String path();

    Component name();

    Component tooltip();

    record Toggle<D>(String path, Component name, Component tooltip, ChaosSettingImpact impact, boolean defaultValue, boolean reloadsRenderer, Predicate<D> get, BiConsumer<D, Boolean> set) implements ChaosSetting<D> {
    }

    record Whole<D>(String path, Component name, Component tooltip, ChaosSettingImpact impact, int defaultValue, int min, int max, int step, IntFunction<Component> format, ToIntFunction<D> get, ObjIntConsumer<D> set) implements ChaosSetting<D> {
    }

    /** {@code enabled} false shows the setting greyed out, as on hardware it does not apply to. */
    record Choice<D, E extends Enum<E>>(String path, Component name, Component tooltip, ChaosSettingImpact impact, Class<E> type, E defaultValue, Function<E, Component> format, boolean enabled, boolean reloadsRenderer, Function<D, E> get, BiConsumer<D, E> set) implements ChaosSetting<D> {
    }

    /** Opens another screen, which returns to the one it was opened from. */
    record Link<D>(String path, Component name, Component tooltip, UnaryOperator<Screen> open) implements ChaosSetting<D> {
    }

    /** Settings shown together; {@code name} is null for a group without a title. */
    record Group<D>(String path, Component name, List<ChaosSetting<D>> settings) {
    }

    /** A page of groups; {@code id} names it in Embeddium. */
    record Page<D>(String id, Component title, List<Group<D>> groups) {
    }
}

package dev.elifian.chaoslib.core.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** One row of a paged settings screen; {@code impact}, {@code checked}, {@code check} and {@code preview} may be null. */
public sealed interface ChaosSettingsOption {
    Component name();

    Component tooltip();

    Impact impact();

    boolean isActive();

    boolean isChanged();

    record Toggle(Component name, Component tooltip, Impact impact, BooleanSupplier value, Consumer<Boolean> apply, BooleanSupplier changed) implements ChaosSettingsOption {
        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public boolean isChanged() {
            return this.changed.getAsBoolean();
        }
    }

    record Slider(Component name, Component tooltip, Impact impact, BooleanSupplier active, DoubleSupplier position, DoubleFunction<Component> label, int min, int max, int step, DoubleConsumer apply, BooleanSupplier checked, Consumer<Boolean> check, DoubleConsumer preview, BooleanSupplier changed) implements ChaosSettingsOption {
        public static int valueAt(double position, int min, int max, int step) {
            int steps = (max - min) / step;
            return min + (int) Math.round(Mth.clamp(position, 0.0, 1.0) * steps) * step;
        }

        public int currentValue() {
            return valueAt(this.position.getAsDouble(), this.min, this.max, this.step);
        }

        public static double positionAt(int value, int min, int max) {
            return (Mth.clamp(value, min, max) - min) / (double) (max - min);
        }

        public double positionOf(int value) {
            return positionAt(value, this.min, this.max);
        }

        public boolean hasCheckBox() {
            return this.checked != null;
        }

        public boolean hasPreview() {
            return this.preview != null;
        }

        @Override
        public boolean isActive() {
            return this.active.getAsBoolean() && (!this.hasCheckBox() || this.checked.getAsBoolean());
        }

        @Override
        public boolean isChanged() {
            return this.changed.getAsBoolean();
        }
    }

    record Cycle(Component name, Component tooltip, Impact impact, BooleanSupplier active, Supplier<Component> label, IntConsumer step, BooleanSupplier checked, Consumer<Boolean> check, BooleanSupplier changed) implements ChaosSettingsOption {
        public boolean hasCheckBox() {
            return this.checked != null;
        }

        @Override
        public boolean isActive() {
            return this.active.getAsBoolean() && (!this.hasCheckBox() || this.checked.getAsBoolean());
        }

        @Override
        public boolean isChanged() {
            return this.changed.getAsBoolean();
        }
    }

    /** The cost line a row shows under its tooltip. */
    interface Impact {
        Component label();
    }

    record Action(Component name, Component tooltip, Impact impact, BooleanSupplier active, Supplier<Component> label, Consumer<Screen> open, BooleanSupplier checked, Runnable check, boolean isHighlighted, BooleanSupplier changed) implements ChaosSettingsOption {
        public boolean hasCheckBox() {
            return this.checked != null;
        }

        @Override
        public boolean isActive() {
            return this.active.getAsBoolean();
        }

        @Override
        public boolean isChanged() {
            return this.changed.getAsBoolean();
        }
    }
}

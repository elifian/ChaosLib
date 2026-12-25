package dev.elifian.chaoslib.core.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Pending values of a settings screen; nothing reaches the settings until {@link #apply()}. */
public final class ChaosSettingsChanges {
    private final List<Value<?>> values = new ArrayList<>();
    private final Runnable commit;

    /** {@code commit} runs after every changed value was written, to save or reload what they changed. */
    public ChaosSettingsChanges(Runnable commit) {
        this.commit = commit;
    }

    public <T> Value<T> track(T loaded, Consumer<T> apply) {
        Value<T> value = new Value<>(loaded, apply);
        this.values.add(value);
        return value;
    }

    public boolean hasChanges() {
        for (Value<?> value : this.values) {
            if (value.isChanged()) return true;
        }
        return false;
    }

    public void apply() {
        for (Value<?> value : this.values) value.commit();
        this.commit.run();
    }

    public static final class Value<T> {
        private final Consumer<T> apply;
        private T loaded;
        private T pending;

        private Value(T loaded, Consumer<T> apply) {
            this.apply = apply;
            this.loaded = loaded;
            this.pending = loaded;
        }

        public T get() {
            return this.pending;
        }

        public void set(T value) {
            this.pending = value;
        }

        public boolean isChanged() {
            return !this.pending.equals(this.loaded);
        }

        private void commit() {
            if (this.isChanged()) {
                this.apply.accept(this.pending);
                this.loaded = this.pending;
            }
        }
    }
}

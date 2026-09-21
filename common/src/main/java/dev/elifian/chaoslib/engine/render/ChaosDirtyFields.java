package dev.elifian.chaoslib.engine.render;

import java.util.EnumSet;

/** Allocation-free dirty mask for retained instance updates. */
public final class ChaosDirtyFields {
    private int bits;

    public void mark(ChaosInstanceLayout.Field field) {
        this.bits |= 1 << field.ordinal();
    }

    public void markAll(ChaosInstanceLayout layout) {
        for (ChaosInstanceLayout.Field field : layout.fields()) {
            mark(field);
        }
    }

    public boolean contains(ChaosInstanceLayout.Field field) {
        return (this.bits & (1 << field.ordinal())) != 0;
    }

    public boolean isEmpty() {
        return this.bits == 0;
    }

    public void clear() {
        this.bits = 0;
    }
}

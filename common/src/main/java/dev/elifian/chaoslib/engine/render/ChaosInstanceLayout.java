package dev.elifian.chaoslib.engine.render;

import java.util.EnumSet;
import java.util.Set;

/** Declares which fixed retained-engine fields a renderer writes. Layouts are immutable and shared. */
public final class ChaosInstanceLayout {
    public enum Field {
        TRANSFORM,
        LIGHT,
        TINT,
        ANIMATION,
        VISIBILITY
    }

    public static final ChaosInstanceLayout STANDARD = new ChaosInstanceLayout(EnumSet.allOf(Field.class));

    private final Set<Field> fields;

    private ChaosInstanceLayout(Set<Field> fields) {
        this.fields = Set.copyOf(fields);
    }

    public static ChaosInstanceLayout of(Field first, Field... rest) {
        EnumSet<Field> fields = EnumSet.of(first, rest);
        fields.add(Field.TRANSFORM);
        fields.add(Field.VISIBILITY);
        return new ChaosInstanceLayout(fields);
    }

    public boolean contains(Field field) {
        return this.fields.contains(field);
    }

    public Set<Field> fields() {
        return this.fields;
    }
}

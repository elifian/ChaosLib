package dev.elifian.chaoslib.api.blockdata;

import com.mojang.serialization.Codec;
import dev.elifian.chaoslib.engine.blockdata.DataKeyRegistry;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * Identifies one field of {@link BlockData} storage.
 *
 * <p>A key is either:
 * <ul>
 *     <li><b>dense</b> - a small, always-present, fixed-width unsigned integer or boolean. Stored as a plain
 *     primitive array (or bitset) inside the owning section, one slot per one of the 4096 block positions,
 *     never boxed, never {@code null}. Reading an unset position returns {@link #defaultValue()} without
 *     allocating anything.</li>
 *     <li><b>sparse</b> - an arbitrary {@link Codec}-serializable value, stored only for the positions that
 *     actually hold one (backed by a hash map keyed by the in-section local index).</li>
 * </ul>
 *
 * <p>Keys are registered once, typically from a {@code static final} field evaluated at class-load, and must
 * be registered before any {@link BlockData} belonging to a loaded section is read from disk (the id is what
 * ties persisted bytes back to a key on load). Registering two keys under the same {@link #id()} is a bug and
 * throws immediately.
 */
public final class DataKey<T> {
    /** Backing representation of a dense key. */
    public enum DenseWidth {
        BYTE(0xFF),
        SHORT(0xFFFF),
        INT(Integer.MAX_VALUE);

        private final int maxInclusive;

        DenseWidth(int maxInclusive) {
            this.maxInclusive = maxInclusive;
        }

        public static DenseWidth widthFor(int maxValueInclusive) {
            if (maxValueInclusive <= BYTE.maxInclusive) {
                return BYTE;
            }
            if (maxValueInclusive <= SHORT.maxInclusive) {
                return SHORT;
            }
            return INT;
        }
    }

    public enum Kind {
        DENSE_INT,
        DENSE_BOOLEAN,
        SPARSE
    }

    private final ResourceLocation id;
    private final Kind kind;
    private final DenseWidth denseWidth;
    private final int denseIntDefault;
    private final boolean denseBooleanDefault;
    private final Codec<T> sparseCodec;
    private final T sparseDefault;

    private DataKey(
            ResourceLocation id,
            Kind kind,
            DenseWidth denseWidth,
            int denseIntDefault,
            boolean denseBooleanDefault,
            Codec<T> sparseCodec,
            T sparseDefault
    ) {
        this.id = id;
        this.kind = kind;
        this.denseWidth = denseWidth;
        this.denseIntDefault = denseIntDefault;
        this.denseBooleanDefault = denseBooleanDefault;
        this.sparseCodec = sparseCodec;
        this.sparseDefault = sparseDefault;
    }

    /**
     * A dense unsigned integer field in {@code [0, maxValueInclusive]}, packed as a byte/short/int array
     * depending on the requested range (never boxed on the hot path).
     */
    @SuppressWarnings("unchecked")
    public static DataKey<Integer> denseInt(ResourceLocation id, int maxValueInclusive, int defaultValue) {
        if (maxValueInclusive < 0) {
            throw new IllegalArgumentException("maxValueInclusive must be >= 0 for " + id);
        }
        if (defaultValue < 0 || defaultValue > maxValueInclusive) {
            throw new IllegalArgumentException("defaultValue out of range for " + id);
        }
        DataKey<Integer> key = new DataKey<>(
                id, Kind.DENSE_INT, DenseWidth.widthFor(maxValueInclusive), defaultValue, false, null, null
        );
        DataKeyRegistry.register(key);
        return key;
    }

    /** A dense boolean field, packed one bit per position (4096 positions = 512 bytes per section). */
    public static DataKey<Boolean> denseBoolean(ResourceLocation id, boolean defaultValue) {
        DataKey<Boolean> key = new DataKey<>(id, Kind.DENSE_BOOLEAN, null, 0, defaultValue, null, null);
        DataKeyRegistry.register(key);
        return key;
    }

    /**
     * A sparse, arbitrary-type field. Only positions that were explicitly {@link BlockData#set} hold an
     * entry; everything else reads back {@code defaultValue} without allocating.
     */
    public static <T> DataKey<T> sparse(ResourceLocation id, Codec<T> codec, T defaultValue) {
        DataKey<T> key = new DataKey<>(id, Kind.SPARSE, null, 0, false, codec, defaultValue);
        DataKeyRegistry.register(key);
        return key;
    }

    public ResourceLocation id() {
        return id;
    }

    /** Internal: not part of the mod-author-facing contract, used by the engine's storage layer. */
    public Kind kind() {
        return kind;
    }

    /** Internal: valid only for {@link Kind#DENSE_INT} keys. */
    public DenseWidth denseWidth() {
        return denseWidth;
    }

    /** Internal: valid only for {@link Kind#DENSE_INT} keys. */
    public int denseIntDefault() {
        return denseIntDefault;
    }

    /** Internal: valid only for {@link Kind#DENSE_BOOLEAN} keys. */
    public boolean denseBooleanDefault() {
        return denseBooleanDefault;
    }

    /** Internal: valid only for {@link Kind#SPARSE} keys. */
    public Codec<T> sparseCodec() {
        return sparseCodec;
    }

    /** The value every unset position of this key reads back as. */
    @SuppressWarnings("unchecked")
    public T defaultValue() {
        return switch (kind) {
            case DENSE_INT -> (T) Integer.valueOf(denseIntDefault);
            case DENSE_BOOLEAN -> (T) Boolean.valueOf(denseBooleanDefault);
            case SPARSE -> sparseDefault;
        };
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof DataKey<?> other && id.equals(other.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "DataKey[" + id + "]";
    }
}

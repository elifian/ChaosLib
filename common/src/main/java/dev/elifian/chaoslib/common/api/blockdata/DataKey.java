package dev.elifian.chaoslib.common.api.blockdata;

import com.mojang.serialization.Codec;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.blockdata.DataKeyRegistry;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * One field of {@link BlockData}. Dense keys hold small unsigned integers or booleans in a primitive array per
 * section, unboxed; sparse keys hold any {@link Codec} value only at positions that have one. Register keys in
 * constants before any chunk with block data loads, since the id maps saved bytes back to the key; a duplicate id
 * throws.
 */
@ChaosApi.Since("2.2.0")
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
    private final int denseIntMax;
    private final int denseIntDefault;
    private final boolean denseBooleanDefault;
    private final Codec<T> sparseCodec;
    private final T sparseDefault;

    private DataKey(
            ResourceLocation id,
            Kind kind,
            DenseWidth denseWidth,
            int denseIntMax,
            int denseIntDefault,
            boolean denseBooleanDefault,
            Codec<T> sparseCodec,
            T sparseDefault
    ) {
        this.id = id;
        this.kind = kind;
        this.denseWidth = denseWidth;
        this.denseIntMax = denseIntMax;
        this.denseIntDefault = denseIntDefault;
        this.denseBooleanDefault = denseBooleanDefault;
        this.sparseCodec = sparseCodec;
        this.sparseDefault = sparseDefault;
    }

    @SuppressWarnings("unchecked")
    public static DataKey<Integer> denseInt(ResourceLocation id, int maxValueInclusive, int defaultValue) {
        if (maxValueInclusive < 0) {
            throw new IllegalArgumentException("maxValueInclusive must be >= 0 for " + id);
        }
        if (defaultValue < 0 || defaultValue > maxValueInclusive) {
            throw new IllegalArgumentException("defaultValue out of range for " + id);
        }
        DataKey<Integer> key = new DataKey<>(
                id, Kind.DENSE_INT, DenseWidth.widthFor(maxValueInclusive), maxValueInclusive, defaultValue, false, null, null
        );
        DataKeyRegistry.register(key);
        return key;
    }

    /** A dense boolean field, packed one bit per position (4096 positions = 512 bytes per section). */
    public static DataKey<Boolean> denseBoolean(ResourceLocation id, boolean defaultValue) {
        DataKey<Boolean> key = new DataKey<>(id, Kind.DENSE_BOOLEAN, null, 0, 0, defaultValue, null, null);
        DataKeyRegistry.register(key);
        return key;
    }

    /** Only positions written with {@link BlockData#set} hold an entry; others read the default. */
    public static <T> DataKey<T> sparse(ResourceLocation id, Codec<T> codec, T defaultValue) {
        DataKey<T> key = new DataKey<>(id, Kind.SPARSE, null, 0, 0, false, codec, defaultValue);
        DataKeyRegistry.register(key);
        return key;
    }

    public ResourceLocation id() {
        return id;
    }

    /** Engine storage only. */
    public Kind kind() {
        return kind;
    }

    /** Internal: valid only for {@link Kind#DENSE_INT} keys. */
    public DenseWidth denseWidth() {
        return denseWidth;
    }

    /** Internal: valid only for {@link Kind#DENSE_INT} keys. */
    public int denseIntMax() {
        return denseIntMax;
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

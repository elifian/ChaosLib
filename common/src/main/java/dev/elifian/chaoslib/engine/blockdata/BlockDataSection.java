package dev.elifian.chaoslib.engine.blockdata;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.blockdata.DataKey;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.nbt.LongArrayTag;

/**
 * Per-16<sup>3</sup>-section storage for every {@link DataKey}, indexed by the position's
 * {@linkplain #localIndex(int, int, int) local index} (0..4095).
 *
 * <p>Dense keys are backed by a lazily-allocated primitive array (or bitset for booleans): nothing is
 * allocated for a key until the first {@link #set} call touches this section, and reading an unset key
 * returns its {@linkplain DataKey#defaultValue() default} without touching any array. Sparse keys are backed
 * by a per-key {@code Int2ObjectOpenHashMap} holding only the positions that actually have a value.
 *
 * <p>Not thread-safe: all mutation is expected to happen on the owning level's main thread, matching the rest
 * of world/chunk state.
 */
public final class BlockDataSection {
    private static final String BYTE_TAG = "byte";
    private static final String SHORT_TAG = "short";
    private static final String INT_TAG = "int";
    private static final String BOOL_TAG = "bool";
    private static final String SPARSE_TAG = "sparse";
    private static final String SPARSE_INDEX_TAG = "i";
    private static final String SPARSE_VALUE_TAG = "v";

    private final Map<DataKey<?>, byte[]> byteArrays = new HashMap<>();
    private final Map<DataKey<?>, short[]> shortArrays = new HashMap<>();
    private final Map<DataKey<?>, int[]> intArrays = new HashMap<>();
    private final Map<DataKey<?>, long[]> boolBitsets = new HashMap<>();
    private final Map<DataKey<?>, Int2ObjectOpenHashMap<Object>> sparseMaps = new HashMap<>();

    /** Packs a block's in-section coordinates (each 0..15) into its 0..4095 local index. */
    public static int localIndex(int x, int y, int z) {
        return ((y & 0xF) << 8) | ((z & 0xF) << 4) | (x & 0xF);
    }

    public boolean isEmpty() {
        return byteArrays.isEmpty() && shortArrays.isEmpty() && intArrays.isEmpty()
                && boolBitsets.isEmpty() && sparseMaps.isEmpty();
    }

    /** Calls {@code action} with the local index of every position where the boolean {@code key} is set. */
    public void forEachTrue(DataKey<Boolean> key, IntConsumer action) {
        long[] bits = boolBitsets.get(key);
        if (bits == null) {
            return;
        }
        for (int word = 0; word < bits.length; word++) {
            long remaining = bits[word];
            while (remaining != 0) {
                action.accept((word << 6) + Long.numberOfTrailingZeros(remaining));
                remaining &= remaining - 1;
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T get(DataKey<T> key, int localIndex) {
        return switch (key.kind()) {
            case DENSE_INT -> (T) Integer.valueOf(getDenseInt(key, localIndex));
            case DENSE_BOOLEAN -> (T) Boolean.valueOf(getDenseBoolean(key, localIndex));
            case SPARSE -> getSparse(key, localIndex);
        };
    }

    @SuppressWarnings("unchecked")
    public <T> void set(DataKey<T> key, int localIndex, T value) {
        switch (key.kind()) {
            case DENSE_INT -> setDenseInt(key, localIndex, (Integer) value);
            case DENSE_BOOLEAN -> setDenseBoolean(key, localIndex, (Boolean) value);
            case SPARSE -> setSparse(key, localIndex, value);
        }
    }

    /** True if this position holds a value that differs from {@link DataKey#defaultValue()}. */
    public <T> boolean contains(DataKey<T> key, int localIndex) {
        return switch (key.kind()) {
            case DENSE_INT -> getDenseInt(key, localIndex) != key.denseIntDefault();
            case DENSE_BOOLEAN -> getDenseBoolean(key, localIndex) != key.denseBooleanDefault();
            case SPARSE -> sparseMaps.getOrDefault(key, EMPTY_SPARSE).containsKey(localIndex);
        };
    }

    /** Resets a single key at a single position back to its default (frees a sparse entry if present). */
    public <T> void remove(DataKey<T> key, int localIndex) {
        set(key, localIndex, key.defaultValue());
        if (key.kind() == DataKey.Kind.SPARSE) {
            Int2ObjectOpenHashMap<Object> map = sparseMaps.get(key);
            if (map != null) {
                map.remove(localIndex);
                if (map.isEmpty()) {
                    sparseMaps.remove(key);
                }
            }
        }
    }

    /**
     * Wipes every key at one position (used when the block occupying it stops being retained-managed).
     * Returns whether anything was actually cleared.
     */
    public boolean clear(int localIndex) {
        boolean changed = false;
        for (Map.Entry<DataKey<?>, byte[]> entry : byteArrays.entrySet()) {
            byte fill = (byte) entry.getKey().denseIntDefault();
            if (entry.getValue()[localIndex] != fill) {
                entry.getValue()[localIndex] = fill;
                changed = true;
            }
        }
        for (Map.Entry<DataKey<?>, short[]> entry : shortArrays.entrySet()) {
            short fill = (short) entry.getKey().denseIntDefault();
            if (entry.getValue()[localIndex] != fill) {
                entry.getValue()[localIndex] = fill;
                changed = true;
            }
        }
        for (Map.Entry<DataKey<?>, int[]> entry : intArrays.entrySet()) {
            int fill = entry.getKey().denseIntDefault();
            if (entry.getValue()[localIndex] != fill) {
                entry.getValue()[localIndex] = fill;
                changed = true;
            }
        }
        for (Map.Entry<DataKey<?>, long[]> entry : boolBitsets.entrySet()) {
            if (getBit(entry.getValue(), localIndex) != entry.getKey().denseBooleanDefault()) {
                setBit(entry.getValue(), localIndex, entry.getKey().denseBooleanDefault());
                changed = true;
            }
        }
        for (Int2ObjectOpenHashMap<Object> map : sparseMaps.values()) {
            if (map.remove(localIndex) != null) {
                changed = true;
            }
        }
        sparseMaps.values().removeIf(Int2ObjectOpenHashMap::isEmpty);
        return changed;
    }

    private int getDenseInt(DataKey<?> key, int localIndex) {
        return switch (key.denseWidth()) {
            case BYTE -> {
                byte[] array = byteArrays.get(key);
                yield array == null ? key.denseIntDefault() : array[localIndex] & 0xFF;
            }
            case SHORT -> {
                short[] array = shortArrays.get(key);
                yield array == null ? key.denseIntDefault() : array[localIndex] & 0xFFFF;
            }
            case INT -> {
                int[] array = intArrays.get(key);
                yield array == null ? key.denseIntDefault() : array[localIndex];
            }
        };
    }

    private void setDenseInt(DataKey<?> key, int localIndex, int value) {
        switch (key.denseWidth()) {
            case BYTE -> byteArrays.computeIfAbsent(key, k -> filled(new byte[4096], (byte) k.denseIntDefault()))
                    [localIndex] = (byte) value;
            case SHORT -> shortArrays.computeIfAbsent(key, k -> filled(new short[4096], (short) k.denseIntDefault()))
                    [localIndex] = (short) value;
            case INT -> intArrays.computeIfAbsent(key, k -> filled(new int[4096], k.denseIntDefault()))
                    [localIndex] = value;
        }
    }

    private boolean getDenseBoolean(DataKey<?> key, int localIndex) {
        long[] bits = boolBitsets.get(key);
        return bits == null ? key.denseBooleanDefault() : getBit(bits, localIndex);
    }

    private void setDenseBoolean(DataKey<?> key, int localIndex, boolean value) {
        long[] bits = boolBitsets.computeIfAbsent(key, k -> {
            long[] fresh = new long[64];
            if (k.denseBooleanDefault()) {
                Arrays.fill(fresh, -1L);
            }
            return fresh;
        });
        setBit(bits, localIndex, value);
    }

    @SuppressWarnings("unchecked")
    private <T> T getSparse(DataKey<T> key, int localIndex) {
        Int2ObjectOpenHashMap<Object> map = sparseMaps.get(key);
        if (map == null) {
            return key.defaultValue();
        }
        Object value = map.get(localIndex);
        return value == null ? key.defaultValue() : (T) value;
    }

    private <T> void setSparse(DataKey<T> key, int localIndex, T value) {
        sparseMaps.computeIfAbsent(key, k -> new Int2ObjectOpenHashMap<>()).put(localIndex, value);
    }

    private static boolean getBit(long[] bits, int index) {
        return (bits[index >>> 6] & (1L << (index & 0x3F))) != 0L;
    }

    private static void setBit(long[] bits, int index, boolean value) {
        int word = index >>> 6;
        long mask = 1L << (index & 0x3F);
        if (value) {
            bits[word] |= mask;
        } else {
            bits[word] &= ~mask;
        }
    }

    private static byte[] filled(byte[] array, byte value) {
        Arrays.fill(array, value);
        return array;
    }

    private static short[] filled(short[] array, short value) {
        Arrays.fill(array, value);
        return array;
    }

    private static int[] filled(int[] array, int value) {
        Arrays.fill(array, value);
        return array;
    }

    private static final Int2ObjectOpenHashMap<Object> EMPTY_SPARSE = new Int2ObjectOpenHashMap<>();

    // -----------------------------------------------------------------------------------------------------
    // Persistence
    // -----------------------------------------------------------------------------------------------------

    public CompoundTag write() {
        CompoundTag root = new CompoundTag();
        writeDense(root, BYTE_TAG, byteArrays, (tag, key, array) -> tag.put(key, new ByteArrayTag(array)));
        writeDense(root, SHORT_TAG, shortArrays, (tag, key, array) -> {
            int[] widened = new int[array.length];
            for (int i = 0; i < array.length; i++) {
                widened[i] = array[i] & 0xFFFF;
            }
            tag.put(key, new IntArrayTag(widened));
        });
        writeDense(root, INT_TAG, intArrays, (tag, key, array) -> tag.put(key, new IntArrayTag(array)));
        writeDense(root, BOOL_TAG, boolBitsets, (tag, key, array) -> tag.putLongArray(key, array));

        if (!sparseMaps.isEmpty()) {
            CompoundTag sparseRoot = new CompoundTag();
            for (Map.Entry<DataKey<?>, Int2ObjectOpenHashMap<Object>> entry : sparseMaps.entrySet()) {
                sparseRoot.put(entry.getKey().id().toString(), writeSparseMap(entry.getKey(), entry.getValue()));
            }
            root.put(SPARSE_TAG, sparseRoot);
        }
        return root;
    }

    @SuppressWarnings("unchecked")
    private static <T> ListTag writeSparseMap(DataKey<T> key, Int2ObjectOpenHashMap<Object> map) {
        ListTag list = new ListTag();
        for (Int2ObjectMap.Entry<Object> entry : map.int2ObjectEntrySet()) {
            DataResult<Tag> encoded = key.sparseCodec().encodeStart(NbtOps.INSTANCE, (T) entry.getValue());
            Tag encodedTag = encoded.result().orElse(null);
            if (encodedTag == null) {
                ChaosLib.LOGGER.warn(
                        "Failed to encode BlockData sparse value for {} at index {}: {}",
                        key.id(), entry.getIntKey(), encoded.error().map(e -> e.message()).orElse("?")
                );
                continue;
            }
            CompoundTag entryTag = new CompoundTag();
            entryTag.putInt(SPARSE_INDEX_TAG, entry.getIntKey());
            entryTag.put(SPARSE_VALUE_TAG, encodedTag);
            list.add(entryTag);
        }
        return list;
    }

    public static BlockDataSection read(CompoundTag tag) {
        BlockDataSection data = new BlockDataSection();
        readDense(tag, BYTE_TAG, data.byteArrays, (t) -> t instanceof ByteArrayTag byteArrayTag ? byteArrayTag.getAsByteArray() : null, BlockDataSection::identity);
        readDense(tag, SHORT_TAG, data.shortArrays, (t) -> t instanceof IntArrayTag intArrayTag ? intArrayTag.getAsIntArray() : null, BlockDataSection::toShortArray);
        readDense(tag, INT_TAG, data.intArrays, (t) -> t instanceof IntArrayTag intArrayTag ? intArrayTag.getAsIntArray() : null, BlockDataSection::identity);
        readDense(tag, BOOL_TAG, data.boolBitsets, (t) -> t instanceof LongArrayTag longArrayTag ? longArrayTag.getAsLongArray() : null, BlockDataSection::identity);

        if (tag.contains(SPARSE_TAG, Tag.TAG_COMPOUND)) {
            CompoundTag sparseRoot = tag.getCompound(SPARSE_TAG);
            for (String idString : sparseRoot.getAllKeys()) {
                ResourceLocation id = ResourceLocation.tryParse(idString);
                DataKey<?> key = id == null ? null : DataKeyRegistry.byId(id);
                if (key == null || key.kind() != DataKey.Kind.SPARSE) {
                    ChaosLib.LOGGER.warn("Skipping unknown BlockData sparse key '{}' while loading a section", idString);
                    continue;
                }
                data.sparseMaps.put(key, readSparseMap(key, sparseRoot.getList(idString, Tag.TAG_COMPOUND)));
            }
        }
        return data;
    }

    @SuppressWarnings("unchecked")
    private static <T> Int2ObjectOpenHashMap<Object> readSparseMap(DataKey<T> key, ListTag list) {
        Int2ObjectOpenHashMap<Object> map = new Int2ObjectOpenHashMap<>();
        DynamicOps<Tag> ops = NbtOps.INSTANCE;
        for (Tag entry : list) {
            if (!(entry instanceof CompoundTag entryTag)) {
                continue;
            }
            int index = entryTag.getInt(SPARSE_INDEX_TAG);
            DataResult<T> decoded = key.sparseCodec().parse(ops, entryTag.get(SPARSE_VALUE_TAG));
            decoded.result().ifPresentOrElse(
                    value -> map.put(index, (Object) value),
                    () -> ChaosLib.LOGGER.warn("Failed to decode BlockData sparse value for {} at index {}", key.id(), index)
            );
        }
        return map;
    }

    private static byte[] identity(byte[] value) {
        return value;
    }

    private static short[] toShortArray(int[] widened) {
        short[] result = new short[widened.length];
        for (int i = 0; i < widened.length; i++) {
            result[i] = (short) widened[i];
        }
        return result;
    }

    private static int[] identity(int[] value) {
        return value;
    }

    private static long[] identity(long[] value) {
        return value;
    }

    private interface DenseWriter<A> {
        void write(CompoundTag tag, String key, A array);
    }

    private <A> void writeDense(CompoundTag root, String tagName, Map<DataKey<?>, A> arrays, DenseWriter<A> writer) {
        if (arrays.isEmpty()) {
            return;
        }
        CompoundTag group = new CompoundTag();
        for (Map.Entry<DataKey<?>, A> entry : arrays.entrySet()) {
            writer.write(group, entry.getKey().id().toString(), entry.getValue());
        }
        root.put(tagName, group);
    }

    private interface RawExtractor<R> {
        R extract(Tag tag);
    }

    private interface RawConverter<R, A> {
        A convert(R raw);
    }

    private static <A, R> void readDense(
            CompoundTag root,
            String tagName,
            Map<DataKey<?>, A> target,
            RawExtractor<R> extractor,
            RawConverter<R, A> converter
    ) {
        if (!root.contains(tagName, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag group = root.getCompound(tagName);
        for (String idString : group.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(idString);
            DataKey<?> key = id == null ? null : DataKeyRegistry.byId(id);
            if (key == null) {
                ChaosLib.LOGGER.warn("Skipping unknown BlockData dense key '{}' while loading a section", idString);
                continue;
            }
            R raw = extractor.extract(group.get(idString));
            if (raw == null) {
                continue;
            }
            target.put(key, converter.convert(raw));
        }
    }
}

package dev.elifian.chaoslib.common.engine.blockdata;

import com.mojang.serialization.Codec;
import dev.elifian.chaoslib.common.api.blockdata.DataKey;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlockDataSectionTest {
    @Test
    void localIndexWraps() {
        assertEquals(0, BlockDataSection.localIndex(0, 0, 0));
        assertEquals(4095, BlockDataSection.localIndex(15, 15, 15));
        assertEquals(561, BlockDataSection.localIndex(1, 2, 3));
        assertEquals(561, BlockDataSection.localIndex(17, 18, 19));
    }

    @Test
    void denseIntPerPosition() {
        DataKey<Integer> key = DataKey.denseInt(IdentifierUtil.id("chaoslib_test", "section_dense_int"), 250, 7);
        BlockDataSection section = new BlockDataSection();

        section.set(key, 5, 200);
        section.set(key, 10, 3);

        assertEquals(200, section.get(key, 5));
        assertEquals(3, section.get(key, 10));
        assertEquals(7, section.get(key, 6));
        assertTrue(section.contains(key, 5));
        assertFalse(section.contains(key, 6));
    }

    @Test
    void denseBooleanBits() {
        DataKey<Boolean> key = DataKey.denseBoolean(IdentifierUtil.id("chaoslib_test", "section_dense_bool"), false);
        BlockDataSection section = new BlockDataSection();

        section.set(key, 63, true);
        section.set(key, 64, true);

        assertTrue(section.get(key, 63));
        assertTrue(section.get(key, 64));
        assertFalse(section.get(key, 65));
    }

    @Test
    void sparseValue() {
        DataKey<String> key = DataKey.sparse(IdentifierUtil.id("chaoslib_test", "section_sparse"), Codec.STRING, "none");
        BlockDataSection section = new BlockDataSection();

        section.set(key, 100, "hello");

        assertEquals("hello", section.get(key, 100));
        assertEquals("none", section.get(key, 101));
    }

    @Test
    void removeRestoresDefault() {
        DataKey<String> sparse = DataKey.sparse(IdentifierUtil.id("chaoslib_test", "section_remove_sparse"), Codec.STRING, "none");
        DataKey<Integer> dense = DataKey.denseInt(IdentifierUtil.id("chaoslib_test", "section_remove_dense"), 100, 0);
        BlockDataSection section = new BlockDataSection();
        section.set(sparse, 1, "value");
        section.set(dense, 1, 50);

        section.remove(sparse, 1);
        section.remove(dense, 1);

        assertEquals("none", section.get(sparse, 1));
        assertEquals(0, section.get(dense, 1));
        assertFalse(section.contains(sparse, 1));
        assertFalse(section.contains(dense, 1));
    }

    @Test
    void clearOnePosition() {
        DataKey<Integer> dense = DataKey.denseInt(IdentifierUtil.id("chaoslib_test", "section_clear_dense"), 100, 0);
        DataKey<String> sparse = DataKey.sparse(IdentifierUtil.id("chaoslib_test", "section_clear_sparse"), Codec.STRING, "none");
        BlockDataSection section = new BlockDataSection();
        section.set(dense, 1, 50);
        section.set(sparse, 1, "value");
        section.set(dense, 2, 99);

        assertTrue(section.clear(1));

        assertEquals(0, section.get(dense, 1));
        assertEquals("none", section.get(sparse, 1));
        assertEquals(99, section.get(dense, 2));
        assertFalse(section.clear(1));
    }

    @Test
    void roundTripsThroughNbt() {
        DataKey<Integer> dense = DataKey.denseInt(IdentifierUtil.id("chaoslib_test", "section_nbt_int"), 60000, 0);
        DataKey<Boolean> bool = DataKey.denseBoolean(IdentifierUtil.id("chaoslib_test", "section_nbt_bool"), false);
        DataKey<String> sparse = DataKey.sparse(IdentifierUtil.id("chaoslib_test", "section_nbt_sparse"), Codec.STRING, "none");
        BlockDataSection section = new BlockDataSection();
        section.set(dense, 42, 12345);
        section.set(bool, 200, true);
        section.set(sparse, 7, "kept");

        BlockDataSection restored = BlockDataSection.read(section.write());

        assertEquals(12345, restored.get(dense, 42));
        assertEquals(0, restored.get(dense, 43));
        assertTrue(restored.get(bool, 200));
        assertFalse(restored.get(bool, 201));
        assertEquals("kept", restored.get(sparse, 7));
    }

    @Test
    void unknownKeySkipped() {
        CompoundTag sparse = new CompoundTag();
        sparse.put("chaoslib_test:never_registered", new ListTag());
        CompoundTag root = new CompoundTag();
        root.put("sparse", sparse);

        assertTrue(BlockDataSection.read(root).isEmpty());
    }

    @Test
    void emptyWritesNothing() {
        assertTrue(new BlockDataSection().write().isEmpty());
    }
}

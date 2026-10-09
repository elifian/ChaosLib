package dev.elifian.chaoslib.common.engine.blockdata;

import com.mojang.serialization.Codec;
import dev.elifian.chaoslib.common.api.blockdata.DataKey;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlockDataChunkTest {
    @Test
    void evictDropsEmptyOnly() {
        DataKey<Integer> key = DataKey.denseInt(IdentifierUtil.id("chaoslib_test", "chunk_evict"), 100, 0);
        BlockDataChunk chunk = new BlockDataChunk();
        chunk.sectionOrCreate(1);
        chunk.sectionOrCreate(2).set(key, 0, 5);

        chunk.evictIfEmpty(1);
        chunk.evictIfEmpty(2);

        assertNull(chunk.sectionIfPresent(1));
        assertNotNull(chunk.sectionIfPresent(2));
    }

    @Test
    void writeReadRoundTrip() {
        DataKey<String> key = DataKey.sparse(IdentifierUtil.id("chaoslib_test", "chunk_save"), Codec.STRING, "none");
        BlockDataChunk chunk = new BlockDataChunk();
        chunk.sectionOrCreate(-2);
        chunk.sectionOrCreate(4).set(key, 3, "value");

        CompoundTag saved = chunk.write();
        BlockDataChunk loaded = BlockDataChunk.read(saved);

        assertFalse(saved.contains("-2"));
        assertTrue(saved.contains("4"));
        assertNull(loaded.sectionIfPresent(-2));
        assertEquals("value", loaded.sectionIfPresent(4).get(key, 3));
    }
}

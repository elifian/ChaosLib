package dev.elifian.chaoslib.engine.blockdata;

import dev.elifian.chaoslib.api.blockdata.DataKey;
import dev.elifian.chaoslib.util.IdentifierUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

final class BlockDataStorageTest {
    @Test
    void sectionCreatedOnce() {
        BlockDataStorage storage = new BlockDataStorage();

        assertNull(storage.sectionIfPresent(1L));
        BlockDataSection created = storage.sectionOrCreate(1L);

        assertSame(created, storage.sectionIfPresent(1L));
        assertSame(created, storage.sectionOrCreate(1L));
    }

    @Test
    void evictDropsEmptyOnly() {
        DataKey<Integer> key = DataKey.denseInt(IdentifierUtil.id("chaoslib_test", "storage_evict"), 100, 0);
        BlockDataStorage storage = new BlockDataStorage();
        storage.sectionOrCreate(1L);
        storage.sectionOrCreate(2L).set(key, 0, 5);

        storage.evictIfEmpty(1L);
        storage.evictIfEmpty(2L);

        assertNull(storage.sectionIfPresent(1L));
        assertNotNull(storage.sectionIfPresent(2L));
    }
}

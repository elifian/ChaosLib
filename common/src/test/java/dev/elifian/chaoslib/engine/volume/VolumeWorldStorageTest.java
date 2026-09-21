package dev.elifian.chaoslib.engine.volume;

import dev.elifian.chaoslib.api.volume.DataKey;
import dev.elifian.chaoslib.util.IdentifierUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

final class VolumeWorldStorageTest {
    @Test
    void sectionCreatedOnce() {
        VolumeWorldStorage storage = new VolumeWorldStorage();

        assertNull(storage.sectionIfPresent(1L));
        VolumeSectionData created = storage.sectionOrCreate(1L);

        assertSame(created, storage.sectionIfPresent(1L));
        assertSame(created, storage.sectionOrCreate(1L));
    }

    @Test
    void evictDropsEmptyOnly() {
        DataKey<Integer> key = DataKey.denseInt(IdentifierUtil.id("chaoslib_test", "storage_evict"), 100, 0);
        VolumeWorldStorage storage = new VolumeWorldStorage();
        storage.sectionOrCreate(1L);
        storage.sectionOrCreate(2L).set(key, 0, 5);

        storage.evictIfEmpty(1L);
        storage.evictIfEmpty(2L);

        assertNull(storage.sectionIfPresent(1L));
        assertNotNull(storage.sectionIfPresent(2L));
    }
}

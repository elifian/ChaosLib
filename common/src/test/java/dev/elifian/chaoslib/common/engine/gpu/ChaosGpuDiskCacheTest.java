package dev.elifian.chaoslib.common.engine.gpu;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChaosGpuDiskCacheTest {
    private static final long HOUR_MILLIS = 3_600_000L;

    @TempDir
    Path directory;

    @Test
    void keyChangesWithDriverAndSource() {
        String key = ChaosGpuDiskCache.key("Mesa\nRadeon\n4.6 24.1", "abc");
        assertEquals(key, ChaosGpuDiskCache.key("Mesa\nRadeon\n4.6 24.1", "abc"));
        assertNotEquals(key, ChaosGpuDiskCache.key("Mesa\nRadeon\n4.6 24.2", "abc"));
        assertNotEquals(key, ChaosGpuDiskCache.key("Mesa\nRadeon\n4.6 24.1", "abd"));
        assertNotEquals(ChaosGpuDiskCache.key("ab", "c"), ChaosGpuDiskCache.key("a", "bc"));
    }

    @Test
    void writtenPayloadReadsBackCompressed() throws IOException {
        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(this.directory.resolve("missing/gl"), 1 << 20);
        byte[] payload = new byte[4096];
        Arrays.fill(payload, 2048, 4096, (byte) 7);
        cache.write("entry", payload);
        ChaosGpuDiskCache.flush();
        assertArrayEquals(payload, cache.read("entry"));
        assertNull(cache.read("other"));
        assertTrue(Files.size(this.directory.resolve("missing/gl/entry.v2")) < payload.length / 16);
    }

    @Test
    void samePayloadIsNotWrittenAgainButChangedOneIs() throws IOException {
        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(this.directory, 1 << 20);
        cache.write("entry", randomBytes(1, 500));
        ChaosGpuDiskCache.flush();
        Path file = this.directory.resolve("entry.v2");
        FileTime written = FileTime.fromMillis(System.currentTimeMillis() - HOUR_MILLIS);
        Files.setLastModifiedTime(file, written);

        cache.write("entry", randomBytes(1, 500));
        ChaosGpuDiskCache.flush();
        assertEquals(written, Files.getLastModifiedTime(file));

        byte[] changed = randomBytes(2, 500);
        cache.write("entry", changed);
        ChaosGpuDiskCache.flush();
        assertArrayEquals(changed, cache.read("entry"));
    }

    @Test
    void hitRefreshesRecencyOnlyOnceItIsADayOld() throws IOException {
        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(this.directory, 1 << 20);
        cache.write("entry", new byte[] {1, 2, 3});
        ChaosGpuDiskCache.flush();
        Path file = this.directory.resolve("entry.v2");
        FileTime recent = FileTime.fromMillis(System.currentTimeMillis() - HOUR_MILLIS);
        Files.setLastModifiedTime(file, recent);
        cache.read("entry");
        ChaosGpuDiskCache.flush();
        assertEquals(recent, Files.getLastModifiedTime(file));

        long stale = System.currentTimeMillis() - ChaosGpuDiskCache.RECENCY_STEP_MILLIS - HOUR_MILLIS;
        Files.setLastModifiedTime(file, FileTime.fromMillis(stale));
        cache.read("entry");
        ChaosGpuDiskCache.flush();
        assertTrue(Files.getLastModifiedTime(file).toMillis() > stale + ChaosGpuDiskCache.RECENCY_STEP_MILLIS);
    }

    @Test
    void firstWriteSweepsLeftoversOtherFormatsAndUnusedEntries() throws IOException {
        ChaosGpuDiskCache previous = new ChaosGpuDiskCache(this.directory, 1 << 20);
        previous.write("unused", new byte[] {1});
        previous.write("used", new byte[] {2});
        ChaosGpuDiskCache.flush();
        long unusedMillis = System.currentTimeMillis() - ChaosGpuDiskCache.UNUSED_MILLIS - HOUR_MILLIS;
        Files.setLastModifiedTime(this.directory.resolve("unused.v2"), FileTime.fromMillis(unusedMillis));
        Path olderFormat = Files.write(this.directory.resolve("old.bin"), new byte[] {1});
        Path leftover = Files.write(this.directory.resolve("crashed.tmp"), new byte[] {1});

        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(this.directory, 1 << 20);
        cache.write("fresh", new byte[] {3});
        ChaosGpuDiskCache.flush();

        assertNull(cache.read("unused"));
        assertArrayEquals(new byte[] {2}, cache.read("used"));
        assertArrayEquals(new byte[] {3}, cache.read("fresh"));
        assertFalse(Files.exists(olderFormat));
        assertFalse(Files.exists(leftover));
    }

    @Test
    void damagedEntriesAreDroppedAndDeleted() throws IOException {
        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(this.directory, 1 << 20);
        cache.write("flipped", randomBytes(3, 64));
        cache.write("truncated", randomBytes(4, 64));
        ChaosGpuDiskCache.flush();
        Path flipped = this.directory.resolve("flipped.v2");
        byte[] stored = Files.readAllBytes(flipped);
        stored[stored.length - 1] ^= 1;
        Files.write(flipped, stored);
        Path truncated = this.directory.resolve("truncated.v2");
        Files.write(truncated, Arrays.copyOf(Files.readAllBytes(truncated), ChaosGpuDiskCache.HEADER_BYTES + 1));
        Path foreign = Files.write(this.directory.resolve("foreign.v2"), "not a cache file!".getBytes());
        Path empty = Files.write(this.directory.resolve("empty.v2"), new byte[0]);

        assertNull(cache.read("flipped"));
        assertNull(cache.read("truncated"));
        assertNull(cache.read("foreign"));
        assertNull(cache.read("empty"));
        ChaosGpuDiskCache.flush();
        assertFalse(Files.exists(flipped));
        assertFalse(Files.exists(truncated));
        assertFalse(Files.exists(foreign));
        assertFalse(Files.exists(empty));
    }

    @Test
    void overflowEvictsLeastRecentlyUsedDownToTheLowMark() throws IOException {
        ChaosGpuDiskCache probe = new ChaosGpuDiskCache(this.directory.resolve("probe"), 1 << 20);
        probe.write("entry", randomBytes(5, 400));
        ChaosGpuDiskCache.flush();
        long entryBytes = Files.size(this.directory.resolve("probe/entry.v2"));
        Path store = this.directory.resolve("store");
        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(store, entryBytes * 9 / 2);
        long now = System.currentTimeMillis();
        for (int index = 0; index < 4; index++) {
            cache.write("entry" + index, randomBytes(10 + index, 400));
            ChaosGpuDiskCache.flush();
            Files.setLastModifiedTime(store.resolve("entry" + index + ".v2"), FileTime.fromMillis(now - (4 - index) * HOUR_MILLIS));
        }
        cache.write("entry4", randomBytes(14, 400));
        ChaosGpuDiskCache.flush();

        assertNull(cache.read("entry0"));
        assertNull(cache.read("entry1"));
        for (int index = 2; index < 5; index++) assertEquals(400, cache.read("entry" + index).length);
    }

    @Test
    void payloadLargerThanTheLimitIsNotStored() {
        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(this.directory, 64);
        cache.write("large", randomBytes(6, 64));
        ChaosGpuDiskCache.flush();
        assertNull(cache.read("large"));
    }

    @Test
    void removedEntryIsGone() {
        ChaosGpuDiskCache cache = new ChaosGpuDiskCache(this.directory, 1 << 20);
        cache.write("rejected", new byte[] {1});
        cache.remove("rejected");
        ChaosGpuDiskCache.flush();
        assertNull(cache.read("rejected"));
        assertTrue(Files.isDirectory(this.directory));
    }

    private static byte[] randomBytes(long seed, int length) {
        byte[] bytes = new byte[length];
        new Random(seed).nextBytes(bytes);
        return bytes;
    }
}

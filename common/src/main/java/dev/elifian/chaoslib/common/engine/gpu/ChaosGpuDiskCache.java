package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.core.util.ChaosDigests;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Size-limited directory of driver blobs (GL program binaries, Vulkan pipeline caches) keyed by {@link #key}, one
 * deflated file per entry. Reads and decompression run on the caller's thread. Every write, deletion and recency update
 * runs on one shared daemon writer thread: an entry is compressed there, lands in a temporary file in the same directory
 * and replaces the old one atomically without fsync, and an entry that already holds the same payload is not written
 * again. Once per cache and session, at its first write or {@link #SWEEP_DELAY_SECONDS} after it is opened, the writer
 * sweeps the directory: temporary leftovers, files of other formats and entries unused for {@link #UNUSED_MILLIS} go, so
 * entries of a driver that is no longer used age out instead of being wiped when a hybrid laptop switches GPUs. Past the
 * limit the same sweep evicts the least recently used entries down to three quarters of it. Recency is the file's
 * modification time, refreshed by a hit only once it is older than {@link #RECENCY_STEP_MILLIS}. Pending writes are
 * drained at JVM shutdown for a bounded time.
 */
@ChaosApi.Since("3.1.0")
public final class ChaosGpuDiskCache {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/GPU");
    private static final int MAGIC = 0x43484744;
    static final int HEADER_BYTES = 3 * Integer.BYTES;
    /** Carries the format version, so the sweep drops files of older formats without opening them. */
    private static final String SUFFIX = ".v2";
    private static final String TEMPORARY_SUFFIX = ".tmp";
    /** Program binaries shrink about 8x at level 6 and 5x at level 1; inflating runs at over 1 GB/s either way. */
    private static final int COMPRESSION_LEVEL = 6;
    /** Deflate never expands data more than about 1032 times, so a larger declared length marks a damaged header. */
    private static final int MAX_INFLATION = 1032;
    static final long UNUSED_MILLIS = TimeUnit.DAYS.toMillis(30);
    static final long RECENCY_STEP_MILLIS = TimeUnit.DAYS.toMillis(1);
    private static final long SWEEP_DELAY_SECONDS = 60L;
    private static final long SHUTDOWN_DRAIN_SECONDS = 2L;
    private static final ScheduledExecutorService WRITER = startWriter();

    private final Path directory;
    private final long maxBytes;
    /** Bytes of entries on disk, or -1 before the first sweep. Writer thread only. */
    private long storedBytes = -1L;

    /** @param maxBytes limit on the compressed bytes of all entries */
    public ChaosGpuDiskCache(Path directory, long maxBytes) {
        this.directory = directory;
        this.maxBytes = maxBytes;
        WRITER.schedule(this::sweepOnce, SWEEP_DELAY_SECONDS, TimeUnit.SECONDS);
    }

    /** Hex SHA-256 over the driver identity and the source hash; a driver update changes every key. */
    public static String key(String driverIdentity, String sourceHash) {
        MessageDigest digest = ChaosDigests.sha256();
        digest.update(driverIdentity.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        digest.update(sourceHash.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest.digest());
    }

    /** The stored payload, or null when the entry is missing, unreadable or damaged; a damaged entry is queued for deletion. */
    public byte[] read(String key) {
        Path file = this.file(key);
        byte[] stored;
        long modifiedMillis;
        try {
            stored = Files.readAllBytes(file);
            modifiedMillis = Files.getLastModifiedTime(file).toMillis();
        } catch (IOException exception) {
            return null;
        }
        byte[] payload = unpack(stored);
        if (payload == null) {
            LOGGER.warn("Dropping damaged GPU cache entry {}", file);
            this.remove(key);
            return null;
        }
        if (System.currentTimeMillis() - modifiedMillis > RECENCY_STEP_MILLIS) WRITER.execute(() -> touch(file));
        return payload;
    }

    /** Queues the payload for writing; {@code payload} must not change afterwards. */
    public void write(String key, byte[] payload) {
        WRITER.execute(() -> this.store(key, payload));
    }

    /** Queues deletion of an entry the consumer rejected, behind any write of it queued earlier. */
    public void remove(String key) {
        Path file = this.file(key);
        WRITER.execute(() -> {
            long deletedBytes = deleteCounted(file);
            if (this.storedBytes >= 0L) this.storedBytes -= deletedBytes;
        });
    }

    /** Blocks until every write queued before this call has finished. */
    public static void flush() {
        try {
            WRITER.submit(() -> {
            }).get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException exception) {
            throw new IllegalStateException("GPU cache writer failed", exception.getCause());
        }
    }

    static byte[] pack(byte[] payload, int checksum) {
        ByteArrayOutputStream packed = new ByteArrayOutputStream(HEADER_BYTES + payload.length / 4);
        packed.writeBytes(ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN).putInt(MAGIC).putInt(payload.length).putInt(checksum).array());
        Deflater deflater = new Deflater(COMPRESSION_LEVEL);
        try (DeflaterOutputStream deflating = new DeflaterOutputStream(packed, deflater)) {
            deflating.write(payload);
        } catch (IOException exception) {
            throw new IllegalStateException("In-memory deflate failed", exception);
        } finally {
            deflater.end();
        }
        return packed.toByteArray();
    }

    static byte[] unpack(byte[] stored) {
        if (stored.length < HEADER_BYTES) return null;
        ByteBuffer header = ByteBuffer.wrap(stored).order(ByteOrder.LITTLE_ENDIAN);
        if (header.getInt() != MAGIC) return null;
        int length = header.getInt();
        int checksum = header.getInt();
        if (length <= 0 || length > (long) (stored.length - HEADER_BYTES) * MAX_INFLATION) return null;
        byte[] payload = new byte[length];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(stored, HEADER_BYTES, stored.length - HEADER_BYTES);
            if (inflater.inflate(payload) != length || !inflater.finished()) return null;
        } catch (DataFormatException exception) {
            return null;
        } finally {
            inflater.end();
        }
        return checksum(payload) == checksum ? payload : null;
    }

    private Path file(String key) {
        return this.directory.resolve(key + SUFFIX);
    }

    private void store(String key, byte[] payload) {
        Path file = this.file(key);
        Path temporary = this.directory.resolve(key + TEMPORARY_SUFFIX);
        try {
            Files.createDirectories(this.directory);
            if (this.storedBytes < 0L) this.sweep();
            int checksum = checksum(payload);
            long replacedBytes = 0L;
            if (Files.isRegularFile(file)) {
                if (holds(file, payload.length, checksum)) return;
                replacedBytes = Files.size(file);
            }
            byte[] packed = pack(payload, checksum);
            if (packed.length > this.maxBytes) return;
            Files.write(temporary, packed);
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            this.storedBytes += packed.length - replacedBytes;
            if (this.storedBytes > this.maxBytes) this.sweep();
        } catch (IOException exception) {
            LOGGER.warn("Could not write GPU cache entry {}: {}", file, exception.toString());
            deleteQuietly(temporary);
            this.storedBytes = -1L;
        }
    }

    private void sweepOnce() {
        if (this.storedBytes >= 0L) return;
        try {
            this.sweep();
        } catch (IOException exception) {
            LOGGER.warn("Could not sweep GPU cache {}: {}", this.directory, exception.toString());
        }
    }

    /** Deletes temporary leftovers, files of other formats and unused entries, then evicts down to the low mark when still over the limit. */
    private void sweep() throws IOException {
        if (!Files.isDirectory(this.directory)) {
            this.storedBytes = 0L;
            return;
        }
        long oldestKeptMillis = System.currentTimeMillis() - UNUSED_MILLIS;
        List<Entry> entries = new ArrayList<>();
        long totalBytes = 0L;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(this.directory)) {
            for (Path file : files) {
                BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
                if (!attributes.isRegularFile()) continue;
                long modifiedMillis = attributes.lastModifiedTime().toMillis();
                if (!file.getFileName().toString().endsWith(SUFFIX) || modifiedMillis < oldestKeptMillis) {
                    deleteQuietly(file);
                    continue;
                }
                entries.add(new Entry(file, modifiedMillis, attributes.size()));
                totalBytes += attributes.size();
            }
        }
        if (totalBytes > this.maxBytes) {
            long lowMarkBytes = this.maxBytes - this.maxBytes / 4;
            entries.sort(Comparator.comparingLong(Entry::modifiedMillis));
            for (Entry entry : entries) {
                if (totalBytes <= lowMarkBytes) break;
                deleteQuietly(entry.file());
                totalBytes -= entry.bytes();
            }
        }
        this.storedBytes = totalBytes;
    }

    /** Whether the entry's header names this payload; the checksum covers the payload, so equal headers mean equal content. */
    private static boolean holds(Path file, int length, int checksum) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            byte[] header = input.readNBytes(HEADER_BYTES);
            if (header.length < HEADER_BYTES) return false;
            ByteBuffer fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            return fields.getInt() == MAGIC && fields.getInt() == length && fields.getInt() == checksum;
        }
    }

    private static int checksum(byte[] payload) {
        CRC32 crc = new CRC32();
        crc.update(payload);
        return (int) crc.getValue();
    }

    private static void touch(Path file) {
        try {
            Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
        } catch (IOException ignored) {
            // A read-only or concurrently swept cache still serves hits; the entry only keeps its older recency.
        }
    }

    /** Deletes the entry and returns its size, 0 when it was missing or could not be deleted. */
    private static long deleteCounted(Path file) {
        try {
            long size = Files.size(file);
            Files.delete(file);
            return size;
        } catch (IOException exception) {
            return 0L;
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            LOGGER.warn("Could not delete GPU cache file {}: {}", file, exception.toString());
        }
    }

    private static ScheduledExecutorService startWriter() {
        ScheduledExecutorService writer = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "ChaosLib GPU cache writer");
            thread.setDaemon(true);
            return thread;
        });
        Runtime.getRuntime().addShutdownHook(new Thread(() -> drain(writer), "ChaosLib GPU cache drain"));
        return writer;
    }

    private static void drain(ScheduledExecutorService writer) {
        try {
            writer.submit(() -> {
            }).get(SHUTDOWN_DRAIN_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException exception) {
            LOGGER.warn("GPU cache writes were still pending at shutdown");
        }
    }

    private record Entry(Path file, long modifiedMillis, long bytes) {
    }
}

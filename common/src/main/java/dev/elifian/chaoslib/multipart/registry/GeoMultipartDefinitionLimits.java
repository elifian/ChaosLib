package dev.elifian.chaoslib.multipart.registry;

/** Network and parser budgets for server-provided multipart definitions. */
public final class GeoMultipartDefinitionLimits {
    public static final int FORMAT_VERSION = 1;
    public static final int MAX_DEFINITION_BYTES = 512 * 1024;
    public static final int CHUNK_BYTES = 24 * 1024;
    public static final int MAX_CHUNKS = (MAX_DEFINITION_BYTES + CHUNK_BYTES - 1) / CHUNK_BYTES;
    public static final int MAX_PARTS = 256;
    public static final int MAX_BOXES_PER_PART = 64;
    public static final int MAX_TOTAL_BOXES = 4096;
    public static final int MAX_NAME_BYTES = 128;
    public static final int HASH_BYTES = 32;
    public static final int MAX_PENDING_DEFINITIONS = 16;
    public static final long ASSEMBLY_TIMEOUT_MILLIS = 10_000L;

    private GeoMultipartDefinitionLimits() {
    }
}

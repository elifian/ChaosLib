package dev.elifian.chaoslib.common.multipart.registry;

import dev.elifian.chaoslib.common.api.multipart.ChaosMultipartLimits;

public final class GeoMultipartDefinitionLimits {
    public static final int FORMAT_VERSION = 1;
    public static final int CHUNK_BYTES = 24 * 1024;
    public static final int MAX_NAME_BYTES = 128;
    public static final int HASH_BYTES = 32;
    public static final int MAX_PENDING_DEFINITIONS = 16;
    public static final long ASSEMBLY_TIMEOUT_MILLIS = 10_000L;

    public static int maxChunks() {
        return (ChaosMultipartLimits.get().maxDefinitionBytes() + CHUNK_BYTES - 1) / CHUNK_BYTES;
    }

    private GeoMultipartDefinitionLimits() {
    }
}

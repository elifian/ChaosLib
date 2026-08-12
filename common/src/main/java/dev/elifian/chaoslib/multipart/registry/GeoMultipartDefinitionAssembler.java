package dev.elifian.chaoslib.multipart.registry;

import dev.elifian.chaoslib.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.api.multipart.GeoMultipartDefinition;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Bounded, timeout-aware client assembly of server definition chunks. Timestamps are monotonic
 * milliseconds, not game time.
 */
public final class GeoMultipartDefinitionAssembler {
    private final Map<Key, Pending> pending = new LinkedHashMap<>();

    public synchronized boolean acceptManifest(GeoMultipartDefinitionManifestS2CPacket manifest, long nowMillis) {
        this.expire(nowMillis);
        Key key = keyOf(manifest.definitionId(), manifest.hash());
        if (this.pending.size() >= GeoMultipartDefinitionLimits.MAX_PENDING_DEFINITIONS
                && !this.pending.containsKey(key)) {
            return false;
        }
        int expectedChunks = (manifest.encodedBytes() + GeoMultipartDefinitionLimits.CHUNK_BYTES - 1)
                / GeoMultipartDefinitionLimits.CHUNK_BYTES;
        if (manifest.chunkCount() != expectedChunks) {
            return false;
        }
        this.pending.put(key, new Pending(manifest, nowMillis));
        return true;
    }

    public synchronized Optional<GeoMultipartDefinitionRegistry.Entry> acceptChunk(
            GeoMultipartDefinitionChunkS2CPacket chunk,
            long nowMillis
    ) {
        this.expire(nowMillis);
        byte[] chunkHash = chunk.hash();
        Key key = keyOf(chunk.definitionId(), chunkHash);
        Pending state = this.pending.get(key);
        if (state == null || state.manifest.chunkCount() != chunk.chunkCount()
                || !Arrays.equals(state.manifest.hash(), chunkHash)) {
            return Optional.empty();
        }
        byte[] data = chunk.data();
        int expectedLength = Math.min(
                GeoMultipartDefinitionLimits.CHUNK_BYTES,
                state.manifest.encodedBytes() - chunk.chunkIndex() * GeoMultipartDefinitionLimits.CHUNK_BYTES
        );
        if (data.length != expectedLength) {
            this.pending.remove(key);
            return Optional.empty();
        }
        if (state.chunks[chunk.chunkIndex()] == null) {
            state.chunks[chunk.chunkIndex()] = data;
            state.received++;
        } else if (!Arrays.equals(state.chunks[chunk.chunkIndex()], data)) {
            this.pending.remove(key);
            return Optional.empty();
        }
        if (state.received != state.chunks.length) {
            return Optional.empty();
        }
        this.pending.remove(key);
        ByteArrayOutputStream output = new ByteArrayOutputStream(state.manifest.encodedBytes());
        for (byte[] piece : state.chunks) {
            output.write(piece, 0, piece.length);
        }
        byte[] encoded = output.toByteArray();
        if (encoded.length != state.manifest.encodedBytes()
                || !GeoMultipartDefinitionCodec.hashMatches(encoded, state.manifest.hash())) {
            return Optional.empty();
        }
        GeoMultipartDefinition decoded = GeoMultipartDefinitionCodec.decode(encoded);
        if (!decoded.id().equals(state.manifest.definitionId())
                || decoded.revision() != state.manifest.revision()) {
            return Optional.empty();
        }
        GeoMultipartDefinitionRegistry.Entry entry = GeoMultipartDefinitionRegistry.registerClientEncoded(
                encoded, state.manifest.hash()
        );
        return Optional.of(entry);
    }

    public synchronized int pendingCount() {
        return this.pending.size();
    }

    public synchronized void clear() {
        this.pending.clear();
    }

    private void expire(long nowMillis) {
        this.pending.entrySet().removeIf(entry -> nowMillis - entry.getValue().startedMillis
                > GeoMultipartDefinitionLimits.ASSEMBLY_TIMEOUT_MILLIS);
    }

    private static Key keyOf(ResourceLocation id, byte[] hash) {
        return new Key(id, GeoMultipartDefinitionCodec.compactHash(hash));
    }

    private record Key(ResourceLocation id, long compactHash) {
    }

    private static final class Pending {
        private final GeoMultipartDefinitionManifestS2CPacket manifest;
        private final long startedMillis;
        private final byte[][] chunks;
        private int received;

        private Pending(GeoMultipartDefinitionManifestS2CPacket manifest, long startedMillis) {
            this.manifest = manifest;
            this.startedMillis = startedMillis;
            this.chunks = new byte[manifest.chunkCount()][];
        }
    }
}

package dev.elifian.chaoslib.multipart.registry;

import dev.elifian.chaoslib.api.multipart.GeoMultipartDefinition;
import net.minecraft.resources.ResourceLocation;

import java.security.MessageDigest;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Side-local registry of multipart definitions, keyed by definition id and content hash. Server entries
 * are authoritative; client entries are verified network copies. Only {@link #registerServerOverride}
 * claims an id on its own.
 */
public final class GeoMultipartDefinitionRegistry {
    private static final int MAX_ENTRIES_PER_SIDE = 512;
    private static final Map<Key, Entry> SERVER_ENTRIES = boundedEntries();
    private static final Map<Key, Entry> CLIENT_ENTRIES = boundedEntries();
    private static final Map<ResourceLocation, Entry> SERVER_OVERRIDES = new ConcurrentHashMap<>();

    private static Map<Key, Entry> boundedEntries() {
        return Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Key, Entry> eldest) {
                return this.size() > MAX_ENTRIES_PER_SIDE;
            }
        });
    }

    private GeoMultipartDefinitionRegistry() {
    }

    public static Entry registerServer(GeoMultipartDefinition definition) {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(definition);
        return register(SERVER_ENTRIES, definition, encoded, GeoMultipartDefinitionCodec.hash(encoded));
    }

    /**
     * Registers a definition that replaces whatever rig an owner of this id built for itself. Only one
     * rig per id can hold the override.
     */
    public static Entry registerServerOverride(GeoMultipartDefinition definition) {
        Entry entry = registerServer(definition);
        SERVER_OVERRIDES.compute(definition.id(), (id, previous) ->
                previous != null && previous.definition().revision() > definition.revision() ? previous : entry);
        return SERVER_OVERRIDES.get(definition.id());
    }

    public static Entry registerClientEncoded(byte[] encoded, byte[] expectedHash) {
        if (!GeoMultipartDefinitionCodec.hashMatches(encoded, expectedHash)) {
            throw new IllegalArgumentException("Multipart definition hash mismatch");
        }
        GeoMultipartDefinition definition = GeoMultipartDefinitionCodec.decode(encoded);
        return register(CLIENT_ENTRIES, definition, encoded, expectedHash);
    }

    private static Entry register(
            Map<Key, Entry> entries,
            GeoMultipartDefinition definition,
            byte[] encoded,
            byte[] hash
    ) {
        Key key = new Key(definition.id(), GeoMultipartDefinitionCodec.compactHash(hash));
        return entries.computeIfAbsent(key, ignored -> new Entry(definition, encoded, hash));
    }

    public static Optional<Entry> getServer(ResourceLocation id, byte[] hash) {
        return getServer(id, GeoMultipartDefinitionCodec.compactHash(hash))
                .filter(entry -> entry.hashMatches(hash));
    }

    public static Optional<Entry> getServer(ResourceLocation id, long compactHash) {
        return Optional.ofNullable(SERVER_ENTRIES.get(new Key(id, compactHash)));
    }

    public static Optional<Entry> getServerOverride(ResourceLocation id) {
        return Optional.ofNullable(SERVER_OVERRIDES.get(id));
    }

    public static boolean hasServerOverrides() {
        return !SERVER_OVERRIDES.isEmpty();
    }

    public static Optional<Entry> getClient(ResourceLocation id, long compactHash) {
        return Optional.ofNullable(CLIENT_ENTRIES.get(new Key(id, compactHash)));
    }

    public static void clear() {
        SERVER_ENTRIES.clear();
        SERVER_OVERRIDES.clear();
        CLIENT_ENTRIES.clear();
    }

    public static void clearClient() {
        CLIENT_ENTRIES.clear();
    }

    private record Key(ResourceLocation id, long compactHash) {
    }

    public static final class Entry {
        private final GeoMultipartDefinition definition;
        private final byte[] encoded;
        private final byte[] hash;
        private final long compactHash;

        private Entry(GeoMultipartDefinition definition, byte[] encoded, byte[] hash) {
            this.definition = definition;
            this.encoded = encoded.clone();
            this.hash = hash.clone();
            this.compactHash = GeoMultipartDefinitionCodec.compactHash(this.hash);
        }

        public GeoMultipartDefinition definition() {
            return this.definition;
        }

        public byte[] encoded() {
            return this.encoded.clone();
        }

        public byte[] hash() {
            return this.hash.clone();
        }

        public int encodedLength() {
            return this.encoded.length;
        }

        public long compactHash() {
            return this.compactHash;
        }

        byte[] encodedChunk(int from, int to) {
            byte[] chunk = new byte[to - from];
            System.arraycopy(this.encoded, from, chunk, 0, chunk.length);
            return chunk;
        }

        boolean hashMatches(byte[] expected) {
            return MessageDigest.isEqual(this.hash, expected);
        }
    }
}

package dev.elifian.chaoslib.multipart.registry;

import dev.elifian.chaoslib.network.c2s.GeoMultipartDefinitionRequestC2SPacket;
import dev.elifian.chaoslib.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.platform.Services;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-only sender with a per-player byte budget and per-window request de-duplication. */
public final class GeoMultipartDefinitionServerSync {
    private static final long MAX_BYTES_PER_WINDOW = 2L * GeoMultipartDefinitionLimits.MAX_DEFINITION_BYTES;
    private static final long WINDOW_TICKS = 200L;
    private static final Map<UUID, RequestWindow> REQUEST_WINDOWS = new ConcurrentHashMap<>();

    private GeoMultipartDefinitionServerSync() {
    }

    public static void sendManifest(ServerPlayer player, GeoMultipartDefinitionRegistry.Entry entry) {
        int bytes = entry.encodedLength();
        Services.NETWORK.sendToPlayer(player, new GeoMultipartDefinitionManifestS2CPacket(
                entry.definition().id(), entry.definition().revision(), bytes, chunkCount(bytes), entry.hash()
        ));
    }

    public static void handleRequest(GeoMultipartDefinitionRequestC2SPacket request, ServerPlayer player) {
        GeoMultipartDefinitionRegistry.Entry entry = GeoMultipartDefinitionRegistry
                .getServer(request.definitionId(), request.hash()).orElse(null);
        if (entry == null || !allowRequest(player, entry)) {
            return;
        }
        int chunkCount = chunkCount(entry.encodedLength());
        for (int chunkIndex = 0; chunkIndex < chunkCount; chunkIndex++) {
            int from = chunkIndex * GeoMultipartDefinitionLimits.CHUNK_BYTES;
            int to = Math.min(entry.encodedLength(), from + GeoMultipartDefinitionLimits.CHUNK_BYTES);
            Services.NETWORK.sendToPlayer(player, new GeoMultipartDefinitionChunkS2CPacket(
                    entry.definition().id(), entry.hash(), chunkIndex, chunkCount, entry.encodedChunk(from, to)
            ));
        }
    }

    /** Drops the rate-limit state of a player who left. */
    public static void forget(ServerPlayer player) {
        REQUEST_WINDOWS.remove(player.getUUID());
    }

    private static int chunkCount(int bytes) {
        return (bytes + GeoMultipartDefinitionLimits.CHUNK_BYTES - 1) / GeoMultipartDefinitionLimits.CHUNK_BYTES;
    }

    private static boolean allowRequest(ServerPlayer player, GeoMultipartDefinitionRegistry.Entry entry) {
        long gameTick = player.level().getGameTime();
        pruneStaleWindows(gameTick);
        RequestWindow window = REQUEST_WINDOWS.computeIfAbsent(player.getUUID(), ignored -> new RequestWindow(gameTick));
        synchronized (window) {
            if (gameTick - window.startedTick >= WINDOW_TICKS || gameTick < window.startedTick) {
                window.startedTick = gameTick;
                window.sentBytes = 0L;
                window.served.clear();
            }
            if (!window.served.add(new ServedDefinition(entry.definition().id(), entry.compactHash()))) {
                return false;
            }
            if (window.sentBytes + entry.encodedLength() > MAX_BYTES_PER_WINDOW) {
                return false;
            }
            window.sentBytes += entry.encodedLength();
            return true;
        }
    }

    private static void pruneStaleWindows(long gameTick) {
        REQUEST_WINDOWS.values().removeIf(window -> {
            synchronized (window) {
                return gameTick - window.startedTick > 2L * WINDOW_TICKS || gameTick < window.startedTick;
            }
        });
    }

    private record ServedDefinition(ResourceLocation id, long compactHash) {
    }

    private static final class RequestWindow {
        private final Set<ServedDefinition> served = new HashSet<>();
        private long startedTick;
        private long sentBytes;

        private RequestWindow(long startedTick) {
            this.startedTick = startedTick;
        }
    }
}

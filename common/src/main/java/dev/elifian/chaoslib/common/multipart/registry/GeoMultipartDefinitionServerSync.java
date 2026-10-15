package dev.elifian.chaoslib.common.multipart.registry;

import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.api.multipart.ChaosMultipartLimits;
import dev.elifian.chaoslib.common.network.c2s.GeoMultipartDefinitionRequestC2SPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GeoMultipartDefinitionServerSync {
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

    public static void forget(ServerPlayer player) {
        REQUEST_WINDOWS.remove(player.getUUID());
    }

    private static int chunkCount(int bytes) {
        return (bytes + GeoMultipartDefinitionLimits.CHUNK_BYTES - 1) / GeoMultipartDefinitionLimits.CHUNK_BYTES;
    }

    private static boolean allowRequest(ServerPlayer player, GeoMultipartDefinitionRegistry.Entry entry) {
        long gameTick = ChaosTicks.server();
        pruneStaleWindows(gameTick);
        RequestWindow window = REQUEST_WINDOWS.computeIfAbsent(player.getUUID(),
                ignored -> new RequestWindow(gameTick));
        synchronized (window) {
            if (gameTick - window.startedTick >= WINDOW_TICKS || gameTick < window.startedTick) {
                window.startedTick = gameTick;
                window.sentBytes = 0L;
                window.served.clear();
            }
            if (!window.served.add(new ServedDefinition(entry.definition().id(), entry.compactHash()))) {
                return false;
            }
            if (window.sentBytes + entry.encodedLength() > 2L * ChaosMultipartLimits.get().maxDefinitionBytes()) {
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

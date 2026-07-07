package dev.elifian.chaoslib.util;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class TrackingPlayerUtil {
    private static final Map<ServerWorld, ChunkWatcherSnapshot> WATCHER_CACHE = new WeakHashMap<>();

    private TrackingPlayerUtil() {
    }

    public static List<ServerPlayerEntity> getChunkTrackingPlayers(BlockEntity blockEntity, ServerWorld serverWorld) {
        return getChunkTrackingPlayers(new ChunkPos(blockEntity.getPos()), serverWorld);
    }

    public static List<ServerPlayerEntity> getChunkTrackingPlayers(Entity entity, ServerWorld serverWorld) {
        return getChunkTrackingPlayers(entity.getChunkPos(), serverWorld);
    }

    public static void forEachPlayerInRange(BlockEntity blockEntity, ServerWorld serverWorld, double radiusSquared, Consumer<ServerPlayerEntity> consumer) {
        BlockPos pos = blockEntity.getPos();
        double x = pos.getX() + 0.5d;
        double y = pos.getY() + 0.5d;
        double z = pos.getZ() + 0.5d;

        for (ServerPlayerEntity player : getChunkTrackingPlayers(blockEntity, serverWorld)) {
            if (player.squaredDistanceTo(x, y, z) <= radiusSquared) {
                consumer.accept(player);
            }
        }
    }

    private static List<ServerPlayerEntity> getChunkTrackingPlayers(ChunkPos chunkPos, ServerWorld serverWorld) {
        return WATCHER_CACHE
                .computeIfAbsent(serverWorld, ignored -> new ChunkWatcherSnapshot())
                .getOrCreate(serverWorld, chunkPos);
    }

    private static long toChunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
    }

    private static final class ChunkWatcherSnapshot {
        private final Map<Long, List<ServerPlayerEntity>> playersByChunk = new HashMap<>();
        private long gameTime = Long.MIN_VALUE;

        private List<ServerPlayerEntity> getOrCreate(ServerWorld serverWorld, ChunkPos chunkPos) {
            long currentTime = serverWorld.getTime();
            if (this.gameTime != currentTime) {
                this.gameTime = currentTime;
                this.playersByChunk.clear();
            }

            long chunkKey = toChunkKey(chunkPos.x, chunkPos.z);
            return this.playersByChunk.computeIfAbsent(chunkKey, ignored -> List.copyOf(
                    ((ServerChunkManager) serverWorld.getChunkManager())
                            .threadedAnvilChunkStorage
                            .getPlayersWatchingChunk(chunkPos, false)
            ));
        }
    }
}

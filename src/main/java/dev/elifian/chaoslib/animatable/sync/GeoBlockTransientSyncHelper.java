package dev.elifian.chaoslib.animatable.sync;

import dev.elifian.chaoslib.animatable.state.GeoTransientSyncState;
import dev.elifian.chaoslib.util.TrackingPlayerUtil;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.function.Consumer;

/**
 * Shared helpers for block-entity transient visual sync.
 */
public final class GeoBlockTransientSyncHelper {
    private GeoBlockTransientSyncHelper() {
    }

    public static void request(GeoTransientSyncState state) {
        if (state != null) {
            state.request();
        }
    }

    public static boolean flushIfNeeded(BlockEntity blockEntity, GeoTransientSyncState state, long intervalTicks, Runnable sender) {
        if (!(blockEntity.getWorld() instanceof ServerWorld serverWorld) || state == null || !state.isPending()) {
            return false;
        }

        long gameTime = serverWorld.getTime();
        if (!state.shouldFlush(gameTime, intervalTicks)) {
            return false;
        }

        sender.run();
        state.markFlushed(gameTime);
        return true;
    }

    public static List<ServerPlayerEntity> getChunkTrackingPlayers(BlockEntity blockEntity, ServerWorld serverWorld) {
        return TrackingPlayerUtil.getChunkTrackingPlayers(blockEntity, serverWorld);
    }

    public static void forEachPlayerInRange(BlockEntity blockEntity, ServerWorld serverWorld, double radiusSquared, Consumer<ServerPlayerEntity> consumer) {
        TrackingPlayerUtil.forEachPlayerInRange(blockEntity, serverWorld, radiusSquared, consumer);
    }
}

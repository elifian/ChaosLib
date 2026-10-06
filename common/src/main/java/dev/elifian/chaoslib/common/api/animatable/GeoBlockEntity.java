package dev.elifian.chaoslib.common.api.animatable;

import dev.elifian.chaoslib.common.animatable.state.GeoTransientSyncState;
import dev.elifian.chaoslib.common.animatable.sync.GeoBlockTransientSyncHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.function.Consumer;

/**
 * Extends a stateful block entity with ChaosLib animation and transient-sync hooks.
 *
 * <p>Block entities always use their live renderer. Stateless mass-rendered blocks should implement
 * {@link dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock} instead.
 */
public interface GeoBlockEntity extends GeoAnimatable {
    /** Returns whether this block entity is currently changing its live pose. */
    boolean hasLivePose();

    /** Returns the pose key used for GPU/local pose caching. */
    @Override
    Object getPoseKey();

    /** Returns the animation clock for the current block entity instance. */
    @Override
    default double getTick() {
        if (this instanceof BlockEntity blockEntity && blockEntity.getLevel() != null) {
            return blockEntity.getLevel().getGameTime();
        }
        return 0.0d;
    }

    /** Returns the transient sync state used to rate-limit server-to-client visual sync. */
    default GeoTransientSyncState getTransientState() {
        return null;
    }

    /** Returns the minimum number of ticks between transient sync flushes. */
    default long getTransientSyncIntervalTicks() {
        return 2L;
    }

    /** Marks transient visual state as dirty for later server-to-client sync. */
    default void requestTransientSync() {
        GeoBlockTransientSyncHelper.request(this.getTransientState());
    }

    /** Flushes transient visual state if a sync is pending and the interval has elapsed. */
    default void flushTransientSyncIfNeeded() {
        if (!(this instanceof BlockEntity blockEntity)) {
            return;
        }
        GeoBlockTransientSyncHelper.flushIfNeeded(
                blockEntity,
                this.getTransientState(),
                this.getTransientSyncIntervalTicks(),
                () -> this.sendTransientSync((ServerLevel) blockEntity.getLevel()));
    }

    /** Sends transient visual state to clients tracking this block entity. */
    default void sendTransientSync(ServerLevel serverWorld) {
    }

    /** Returns players currently tracking the chunk that contains this block entity. */
    default List<ServerPlayer> getChunkTrackingPlayers(ServerLevel serverWorld) {
        if (!(this instanceof BlockEntity blockEntity)) {
            return List.of();
        }
        return GeoBlockTransientSyncHelper.getChunkTrackingPlayers(blockEntity, serverWorld);
    }

    /** Invokes a callback for each tracked player inside the given radius. */
    default void forEachTransientSyncPlayer(
            ServerLevel serverWorld, double radiusSquared, Consumer<ServerPlayer> consumer) {
        if (!(this instanceof BlockEntity blockEntity)) {
            return;
        }
        GeoBlockTransientSyncHelper.forEachPlayerInRange(blockEntity, serverWorld, radiusSquared, consumer);
    }
}

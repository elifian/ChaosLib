package dev.elifian.chaoslib.common.api.animatable;

import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.animatable.state.GeoTransientSyncState;
import dev.elifian.chaoslib.common.animatable.sync.GeoBlockTransientSyncHelper;
import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.function.Consumer;

/**
 * Animated block entity drawn by its live renderer. Stateless blocks placed in large numbers should implement
 * {@link dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock} instead.
 */
@ChaosApi.Since("2.2.0")
public interface GeoBlockEntity extends GeoAnimatable {
    /** Whether the live pose is changing now. */
    boolean hasLivePose();

    @Override
    Object getPoseKey();

    @Override
    default double getTick() {
        if (this instanceof BlockEntity blockEntity && blockEntity.getLevel() != null) {
            return ChaosTicks.of(blockEntity.getLevel());
        }
        return 0.0d;
    }

    /** Rate limit state of the server-to-client visual sync. */
    default GeoTransientSyncState getTransientState() {
        return null;
    }

    /** Minimum ticks between visual syncs. */
    default long getTransientSyncIntervalTicks() {
        return 2L;
    }

    default void requestTransientSync() {
        GeoBlockTransientSyncHelper.request(this.getTransientState());
    }

    /** Sends pending visual state once the sync interval has passed. */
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

    default void sendTransientSync(ServerLevel serverWorld) {
    }

    default List<ServerPlayer> getChunkTrackingPlayers(ServerLevel serverWorld) {
        if (!(this instanceof BlockEntity blockEntity)) {
            return List.of();
        }
        return GeoBlockTransientSyncHelper.getChunkTrackingPlayers(blockEntity, serverWorld);
    }

    /** Runs the callback for each tracking player inside the radius. */
    default void forEachTransientSyncPlayer(
            ServerLevel serverWorld, double radiusSquared, Consumer<ServerPlayer> consumer) {
        if (!(this instanceof BlockEntity blockEntity)) {
            return;
        }
        GeoBlockTransientSyncHelper.forEachPlayerInRange(blockEntity, serverWorld, radiusSquared, consumer);
    }
}

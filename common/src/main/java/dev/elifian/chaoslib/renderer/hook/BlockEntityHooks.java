package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlockEntity;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlockEntityManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Entry points used by the block entity mixin, so every injection stays a single call. */
public final class BlockEntityHooks {
    private BlockEntityHooks() {
    }

    /** Drops the client render caches a block state change invalidates. */
    public static void invalidateRenderCaches(BlockEntity blockEntity) {
        if (!(blockEntity instanceof GeoBlockEntity)) {
            return;
        }
        GeoRenderStateAccess renderState = (GeoRenderStateAccess) blockEntity;
        renderState.setGeoEnclosedCullPos(null);
        renderState.setGeoEnclosedCullState(null);
        renderState.setGeoCachedFacingState(null);
    }

    public static void registerRetainedBlockEntity(BlockEntity blockEntity, Level level) {
        if (blockEntity instanceof ChaosRetainedBlockEntity && level.isClientSide) {
            ChaosRetainedBlockEntityManager.markDirty(blockEntity);
        }
    }

    public static void updateRetainedBlockEntity(BlockEntity blockEntity) {
        if (blockEntity instanceof ChaosRetainedBlockEntity) {
            ChaosRetainedBlockEntityManager.markDirty(blockEntity);
        }
    }

    public static void removeRetainedBlockEntity(BlockEntity blockEntity) {
        if (blockEntity instanceof ChaosRetainedBlockEntity) {
            ChaosRetainedBlockEntityManager.remove(blockEntity);
        }
    }
}

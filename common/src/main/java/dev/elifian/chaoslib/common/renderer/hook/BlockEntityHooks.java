package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntity;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntityManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class BlockEntityHooks {
    private BlockEntityHooks() {
    }

    public static void invalidateRenderCaches(BlockEntity blockEntity) {
        if (!(blockEntity instanceof GeoBlockEntity)) return;
        GeoRenderStateAccess renderState = (GeoRenderStateAccess) blockEntity;
        renderState.setGeoEnclosedCullPos(null);
        renderState.setGeoEnclosedCullState(null);
        renderState.setGeoCachedFacingState(null);
    }

    public static void registerRetainedBlockEntity(BlockEntity blockEntity, Level level) {
        if (level.isClientSide() && isRetained(blockEntity)) ChaosEngine.blockEntities().markDirty(blockEntity);
    }

    public static void updateRetainedBlockEntity(BlockEntity blockEntity) {
        if (blockEntity instanceof ChaosRetainedBlockEntity) ChaosEngine.blockEntities().markDirty(blockEntity);
    }

    /** A block entity visual draws for the block state, so a new state (facing, ceiling) needs a new draw. */
    public static void updateBlockEntityVisual(BlockEntity blockEntity) {
        Level level = blockEntity.getLevel();
        if (level != null && level.isClientSide() && ChaosBlockEntityVisuals.hasVisual(blockEntity)) ChaosEngine.blockEntities().markDirty(blockEntity);
    }

    /** A block event of a client block entity can move a visual's parts without a block state change, as a chest lid. */
    public static void wakeVisual(BlockEntity blockEntity) {
        if (blockEntity.getLevel().isClientSide()) ChaosEngine.blockEntities().markMoving(blockEntity);
    }

    public static void removeRetainedBlockEntity(BlockEntity blockEntity) {
        if (isRetained(blockEntity)) ChaosEngine.blockEntities().remove(blockEntity);
    }

    private static boolean isRetained(BlockEntity blockEntity) {
        return blockEntity instanceof ChaosRetainedBlockEntity || ChaosRetainedBlockEntityManager.tracks(blockEntity);
    }
}

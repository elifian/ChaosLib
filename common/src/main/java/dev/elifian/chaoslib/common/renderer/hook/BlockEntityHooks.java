package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntity;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntityManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class BlockEntityHooks {
    private BlockEntityHooks() {
    }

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

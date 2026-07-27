package dev.elifian.chaoslib.platform.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Creates a block entity. */
@FunctionalInterface
public interface ChaosBlockEntityFactory<T extends BlockEntity> {
    T create(BlockPos pos, BlockState state);
}

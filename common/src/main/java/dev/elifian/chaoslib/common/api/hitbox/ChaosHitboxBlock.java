package dev.elifian.chaoslib.common.api.hitbox;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Owner handed to providers registered for a block or block tag, or implemented by a Block class. */
@ChaosApi.Since("3.1.0")
public record ChaosHitboxBlock(Level level, BlockPos pos, BlockState state) {
}

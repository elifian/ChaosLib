package dev.elifian.chaoslib.common.api.particle;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Implemented by a block whose break particles should sample a texture of its own rather than the
 * block atlas sprite vanilla would pick.
 */
public interface ChaosBreakParticleProvider {
    @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos);
}

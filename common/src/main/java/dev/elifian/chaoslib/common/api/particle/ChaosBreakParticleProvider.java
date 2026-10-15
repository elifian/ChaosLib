package dev.elifian.chaoslib.common.api.particle;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Block whose break particles sample its own texture instead of the block atlas sprite. */
@ChaosApi.Since("2.2.0")
public interface ChaosBreakParticleProvider {
    @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos);
}

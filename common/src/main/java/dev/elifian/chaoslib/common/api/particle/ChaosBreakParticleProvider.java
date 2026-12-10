package dev.elifian.chaoslib.common.api.particle;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Break particles that sample a texture of their own instead of the block atlas sprite. Implement it on your Block, or
 * register it for any block or tag through {@link ChaosBlockParticles#register}.
 */
@ChaosApi.Since("2.2.0")
@FunctionalInterface
public interface ChaosBreakParticleProvider {
    /** Texture of the particles, null to keep vanilla particles. */
    @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos);
}

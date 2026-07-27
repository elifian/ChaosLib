package dev.elifian.chaoslib.api.particle;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Implemented by a block whose break particles should sample a texture of its own rather than the
 * block atlas sprite vanilla would pick.
 *
 * <p>Intended for blocks whose appearance is decided at runtime -- a texture that is downloaded,
 * generated, or chosen per block entity -- which therefore never reaches the atlas that
 * {@code TerrainParticle} is limited to. Returning {@code null} falls back to vanilla particles.</p>
 *
 * <p>The texture is sampled at random points, so a source with large transparent regions produces
 * mostly invisible particles;
 * {@link dev.elifian.chaoslib.client.texture.ChaosBreakTextureFactory} packs one into a dense
 * swatch suitable for this.</p>
 */
public interface ChaosBreakParticleProvider {
    @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos);
}

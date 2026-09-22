package dev.elifian.chaoslib.particle.hook;

import dev.elifian.chaoslib.api.particle.ChaosBlockParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Entry points used by the terrain particle mixin, so every injection stays a single call.
 */
public final class TerrainParticleProviderHooks {
    private TerrainParticleProviderHooks() {
    }

    /**
     * Substitutes the particle vanilla builds for block particle effects -- running across a block,
     * landing on it, cracking it -- when the block provides its own texture.
     *
     * @return the replacement particle, or {@code null} to keep vanilla behaviour
     */
    public static @Nullable Particle createParticle(BlockParticleOption options, ClientLevel level,
            double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        BlockState state = options.getState();
        BlockPos pos = sourcePos(state, level, x, y, z);
        if (pos == null) {
            return null;
        }

        ResourceLocation texture = ChaosBlockParticles.textureFor(state, level, pos);
        if (texture == null) {
            return null;
        }

        return ChaosBlockParticles.create(level, x, y, z, xSpeed, ySpeed, zSpeed, state, pos, texture);
    }

    /** Locates the block the effect came from. */
    private static @Nullable BlockPos sourcePos(BlockState state, ClientLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        if (level.getBlockState(pos) == state) {
            return pos;
        }
        BlockPos below = pos.below();
        return level.getBlockState(below) == state ? below : null;
    }
}

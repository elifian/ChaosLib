package dev.elifian.chaoslib.api.particle;

import dev.elifian.chaoslib.client.particle.ChaosBreakParticle;
import dev.elifian.chaoslib.client.particle.ChaosBreakParticles;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Creates block particles that sample a texture of the block's own choosing instead of the block
 * atlas.
 *
 * <p>Vanilla block particles -- breaking, cracking, running across a block -- can only read the
 * atlas, so a block textured at runtime breaks into invisible particles. A block advertises its
 * texture by implementing {@link ChaosBreakParticleProvider}, after which ChaosLib substitutes
 * these particles automatically; the methods here are for spawning them directly.</p>
 */
@ClientOnly
public final class ChaosBlockParticles {
    private ChaosBlockParticles() {
    }

    /**
     * The texture the given block wants its particles drawn from, or {@code null} if it does not
     * provide one -- in which case the caller should leave vanilla's particle alone.
     */
    public static @Nullable ResourceLocation textureFor(BlockState state, BlockGetter level, @Nullable BlockPos pos) {
        if (pos == null || !(state.getBlock() instanceof ChaosBreakParticleProvider provider)) {
            return null;
        }
        return provider.getBreakParticleTexture(state, level, pos);
    }

    /**
     * A single particle, equivalent to vanilla's terrain particle but bound to {@code texture}.
     */
    public static Particle create(ClientLevel level, double x, double y, double z,
                                  double xSpeed, double ySpeed, double zSpeed,
                                  BlockState state, BlockPos pos, ResourceLocation texture) {
        return new ChaosBreakParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, state, pos, texture);
    }

    /**
     * The full burst a block gives off when broken, spread over its shape the way vanilla does.
     */
    public static void spawnDestroyEffects(ClientLevel level, BlockPos pos, BlockState state, ResourceLocation texture) {
        ChaosBreakParticles.spawnDestroyEffects(level, pos, state, texture);
    }
}

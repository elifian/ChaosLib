package dev.elifian.chaoslib.particle.hook;

import dev.elifian.chaoslib.api.particle.ChaosBlockParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Entry points used by the particle engine mixin, so every injection stays a single call.
 */
public final class ParticleEngineHooks {
    private ParticleEngineHooks() {
    }

    /**
     * Routes the break burst of a block that provides its own particle texture.
     *
     * @return whether the vanilla break burst has been replaced and must be skipped
     */
    public static boolean destroy(@Nullable ClientLevel level, BlockPos pos, BlockState state) {
        if (level == null) {
            return false;
        }

        ResourceLocation texture = ChaosBlockParticles.textureFor(state, level, pos);
        if (texture == null) {
            return false;
        }

        ChaosBlockParticles.spawnDestroyEffects(level, pos, state, texture);
        return true;
    }
}

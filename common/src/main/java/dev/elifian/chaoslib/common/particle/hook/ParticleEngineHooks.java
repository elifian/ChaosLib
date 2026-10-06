package dev.elifian.chaoslib.common.particle.hook;

import dev.elifian.chaoslib.common.api.particle.ChaosBlockParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class ParticleEngineHooks {
    private ParticleEngineHooks() {
    }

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

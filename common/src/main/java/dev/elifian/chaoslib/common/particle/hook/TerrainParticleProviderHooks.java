package dev.elifian.chaoslib.common.particle.hook;

import dev.elifian.chaoslib.common.api.particle.ChaosBlockParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class TerrainParticleProviderHooks {
    private TerrainParticleProviderHooks() {
    }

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

    private static @Nullable BlockPos sourcePos(BlockState state, ClientLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        if (level.getBlockState(pos) == state) {
            return pos;
        }
        BlockPos below = pos.below();
        return level.getBlockState(below) == state ? below : null;
    }
}

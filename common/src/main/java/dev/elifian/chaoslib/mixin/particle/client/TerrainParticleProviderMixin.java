package dev.elifian.chaoslib.mixin.particle.client;

import dev.elifian.chaoslib.api.particle.ChaosBlockParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Substitutes the particle vanilla builds for block particle effects -- running across a block,
 * landing on it, cracking it -- when the block provides its own texture. This is the single point
 * every {@code ParticleTypes.BLOCK} effect goes through.
 */
@Mixin(TerrainParticle.Provider.class)
abstract class TerrainParticleProviderMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void chaosCreateCustomBlockParticle(
            BlockParticleOption options,
            ClientLevel level,
            double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed,
            CallbackInfoReturnable<Particle> info) {
        BlockState state = options.getState();
        BlockPos pos = sourcePos(state, level, x, y, z);
        if (pos == null) {
            return;
        }

        ResourceLocation texture = ChaosBlockParticles.textureFor(state, level, pos);
        if (texture == null) {
            return;
        }

        info.setReturnValue(ChaosBlockParticles.create(level, x, y, z, xSpeed, ySpeed, zSpeed, state, pos, texture));
    }

    /**
     * Locates the block the effect came from. Vanilla spawns running and landing particles just
     * above the surface, so the point itself usually lands in the air block above; the block below
     * is checked as well. Forge carries the real position on the particle options, but that is a
     * loader extension, and this has to work on both.
     */
    @Unique
    private static @Nullable BlockPos sourcePos(BlockState state, ClientLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        if (level.getBlockState(pos) == state) {
            return pos;
        }
        BlockPos below = pos.below();
        return level.getBlockState(below) == state ? below : null;
    }
}

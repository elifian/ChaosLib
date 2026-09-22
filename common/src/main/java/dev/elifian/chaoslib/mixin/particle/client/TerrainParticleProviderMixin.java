package dev.elifian.chaoslib.mixin.particle.client;

import dev.elifian.chaoslib.particle.hook.TerrainParticleProviderHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.particles.BlockParticleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Substitutes the particle vanilla builds for block particle effects -- running across a block,
 * landing on it, cracking it -- when the block provides its own texture.
 */
@Mixin(TerrainParticle.Provider.class)
abstract class TerrainParticleProviderMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void chaosCreateCustomBlockParticle(BlockParticleOption options, ClientLevel level,
            double x, double y, double z, double xSpeed, double ySpeed, double zSpeed,
            CallbackInfoReturnable<Particle> info) {
        Particle particle = TerrainParticleProviderHooks.createParticle(options, level, x, y, z, xSpeed, ySpeed, zSpeed);
        if (particle != null) {
            info.setReturnValue(particle);
        }
    }
}

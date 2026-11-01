package dev.elifian.chaoslib.common.mixin.particle.client;

import dev.elifian.chaoslib.common.particle.hook.TerrainParticleProviderHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.particles.BlockParticleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#if MC >= 26.3
//$$ import net.minecraft.util.RandomSource;
//#endif

@Mixin(TerrainParticle.Provider.class)
abstract class TerrainParticleProviderMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
//#if MC >= 26.3
    //$$ private void chaosCreateCustomBlockParticle(BlockParticleOption options, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, RandomSource random, CallbackInfoReturnable<Particle> info) {
//#else
    private void chaosCreateCustomBlockParticle(BlockParticleOption options, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, CallbackInfoReturnable<Particle> info) {
//#endif
        Particle particle = TerrainParticleProviderHooks.createParticle(options, level, x, y, z, xSpeed, ySpeed, zSpeed);
        if (particle != null) info.setReturnValue(particle);
    }
}

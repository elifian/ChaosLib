package dev.elifian.chaoslib.mixin.particle.client;

import dev.elifian.chaoslib.api.particle.ChaosBlockParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes the break burst of a block that provides its own particle texture. Vanilla would sample
 * the block atlas, which a runtime texture never reaches, so those blocks would break into
 * invisible particles.
 */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
    @Shadow
    @Final
    protected ClientLevel level;

    @Inject(method = "destroy", at = @At("HEAD"), cancellable = true)
    private void chaosSpawnCustomBreakParticles(BlockPos pos, BlockState state, CallbackInfo info) {
        if (this.level == null) {
            return;
        }

        ResourceLocation texture = ChaosBlockParticles.textureFor(state, this.level, pos);
        if (texture == null) {
            return;
        }

        ChaosBlockParticles.spawnDestroyEffects(this.level, pos, state, texture);
        info.cancel();
    }
}

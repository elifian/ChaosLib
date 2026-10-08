package dev.elifian.chaoslib.common.mixin.particle.client;

import dev.elifian.chaoslib.common.particle.hook.ParticleEngineHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
    @Shadow
    @Final
    protected ClientLevel level;

    @Inject(method = "destroy", at = @At("HEAD"), cancellable = true)
    private void chaosSpawnCustomBreakParticles(BlockPos pos, BlockState state, CallbackInfo info) {
        if (ParticleEngineHooks.destroy(this.level, pos, state)) {
            info.cancel();
        }
    }
}

//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.particle.client;

import dev.elifian.chaoslib.common.particle.hook.ParticleEngineHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelDestroyEffectMixin {
    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void chaosSpawnCustomBreakParticles(BlockPos pos, BlockState state, CallbackInfo info) {
        if (ParticleEngineHooks.destroy((ClientLevel) (Object) this, pos, state)) info.cancel();
    }
}

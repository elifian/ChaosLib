package dev.elifian.chaoslib.common.mixin.render.client;

import dev.elifian.chaoslib.common.client.block.ChaosAnimatedBlockInteraction;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void carryOnAnimatedRetainedBlock(CallbackInfo info) {
        ChaosAnimatedBlockInteraction.carryLocalPlayer((LocalPlayer) (Object) this);
    }
}

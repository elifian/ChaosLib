package dev.elifian.chaoslib.mixin.multipart.client;

import dev.elifian.chaoslib.multipart.hook.GeoMultipartClientHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class ClientPlayerInteractionManagerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "attack", at = @At("HEAD"))
    private void sendVirtualMultipartAttackHint(Player player, Entity target, CallbackInfo ci) {
        GeoMultipartClientHooks.sendAttackHint(this.minecraft);
    }

    @Inject(method = "interact", at = @At("HEAD"))
    private void sendVirtualMultipartUseHint(Player player, Entity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        GeoMultipartClientHooks.sendUseHint(this.minecraft);
    }

    @Inject(method = "interactAt", at = @At("HEAD"))
    private void sendVirtualMultipartUseAtLocationHint(Player player, Entity entity, EntityHitResult hitResult, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        GeoMultipartClientHooks.sendUseHint(this.minecraft);
    }
}

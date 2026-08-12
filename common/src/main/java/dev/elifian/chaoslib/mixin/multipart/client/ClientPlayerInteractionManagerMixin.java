package dev.elifian.chaoslib.mixin.multipart.client;

import dev.elifian.chaoslib.multipart.hook.GeoMultipartClientHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
abstract class ClientPlayerInteractionManagerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    /** Only the vanilla local attack delay is still applied here; the server resolves the hit part. */
    @Inject(method = "attack", at = @At("HEAD"))
    private void applyVirtualMultipartAttackDelay(Player player, Entity target, CallbackInfo ci) {
        GeoMultipartClientHooks.sendAttackHint(this.minecraft);
    }
}

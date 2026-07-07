package dev.elifian.chaoslib.mixin.multipart.client;

import dev.elifian.chaoslib.client.multipart.GeoMultipartRaycastHelper;
import dev.elifian.chaoslib.init.ModNetworkRegistries;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.network.c2s.GeoMultipartMeleeHitHintC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartUseHintC2SPacket;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.ActionResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(ClientPlayerInteractionManager.class)
abstract class ClientPlayerInteractionManagerMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void sendVirtualMultipartAttackHint(PlayerEntity player, Entity target, CallbackInfo ci) {
        this.findMultipartHit()
                .ifPresent(hit -> {
                    Entity owner = hit.part().getOwner();
                    if (!(owner instanceof GeoMultipartEntity)) {
                        return;
                    }
                    ModNetworkRegistries.CHANNEL.sendToServer(
                            new GeoMultipartMeleeHitHintC2SPacket(owner.getId(), hit.part().getTrackedBoneName())
                    );
                    if (this.client.interactionManager != null && this.client.interactionManager.hasLimitedAttackSpeed()) {
                        ((MinecraftClientAccessor) this.client).setAttackCooldown(10);
                    }
                });
    }

    @Inject(method = "interactEntity", at = @At("HEAD"))
    private void sendVirtualMultipartUseHint(PlayerEntity player, Entity entity, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        this.sendMultipartUseHint();
    }

    @Inject(method = "interactEntityAtLocation", at = @At("HEAD"))
    private void sendVirtualMultipartUseAtLocationHint(PlayerEntity player, Entity entity, EntityHitResult hitResult, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        this.sendMultipartUseHint();
    }

    @Unique
    private Optional<GeoMultipartHitResult> findMultipartHit() {
        if (this.client.getCameraEntity() == null) {
            return Optional.empty();
        }

        return GeoMultipartRaycastHelper.findMultipartPartHit(this.client, this.client.getCameraEntity(), this.client.getTickDelta());
    }

    @Unique
    private void sendMultipartUseHint() {
        this.findMultipartHit().ifPresent(hit -> {
            Entity owner = hit.part().getOwner();
            if (!(owner instanceof GeoMultipartEntity)) {
                return;
            }
            ModNetworkRegistries.CHANNEL.sendToServer(
                    new GeoMultipartUseHintC2SPacket(owner.getId(), hit.part().getTrackedBoneName())
            );
        });
    }
}

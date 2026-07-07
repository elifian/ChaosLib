package dev.elifian.chaoslib.mixin.multipart.client;

import dev.elifian.chaoslib.client.multipart.GeoMultipartRaycastHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow
    @Final
    MinecraftClient client;

    @Inject(method = "updateTargetedEntity", at = @At("TAIL"))
    private void updateMultipartTarget(float tickDelta, CallbackInfo ci) {
        if (this.client.getCameraEntity() == null) {
            return;
        }

        GeoMultipartRaycastHelper.findMultipartHit(this.client, this.client.getCameraEntity(), tickDelta).ifPresentOrElse(hitResult -> {
            this.client.crosshairTarget = hitResult;
            this.client.targetedEntity = hitResult.getEntity();
        }, () -> {
        });
    }
}

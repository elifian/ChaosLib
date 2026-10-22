//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.multipart.client;

import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartClientHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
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
    Minecraft minecraft;

    @Inject(method = "pick", at = @At("TAIL"))
    private void updateMultipartTarget(float tickDelta, CallbackInfo ci) {
        GeoMultipartClientHooks.updatePickTarget(this.minecraft, tickDelta);
    }
}

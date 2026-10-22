//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.multipart.client;

import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartClientHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftPickMixin {
    @Inject(method = "pick", at = @At("TAIL"))
    private void updateMultipartTarget(float partialTicks, CallbackInfo ci) {
        GeoMultipartClientHooks.updatePickTarget((Minecraft) (Object) this, partialTicks);
    }
}

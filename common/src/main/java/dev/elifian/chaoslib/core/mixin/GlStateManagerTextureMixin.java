//#file-if MC < 26.3
package dev.elifian.chaoslib.core.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GlStateManager.class, remap = false)
abstract class GlStateManagerTextureMixin {
    @Inject(method = "_deleteTexture", at = @At("HEAD"))
    private static void chaoslib$forgetFramebuffers(int texture, CallbackInfo ci) {
        ChaosGlInterop.forgetDeletedTexture(texture);
    }

    @Inject(method = "_deleteTextures", at = @At("HEAD"))
    private static void chaoslib$forgetFramebuffers(int[] textures, CallbackInfo ci) {
        for (int texture : textures) ChaosGlInterop.forgetDeletedTexture(texture);
    }
}

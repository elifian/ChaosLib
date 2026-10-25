//#file-if MC < 26.3
package dev.elifian.chaoslib.core.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlStateTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GlStateManager.class, remap = false)
abstract class GlStateManagerRenderStateMixin {
    @Inject(method = "_enableDepthTest", at = @At("TAIL"))
    private static void chaoslib$trackDepthTestEnabled(CallbackInfo ci) {
        ChaosGlStateTracker.depthTest(true);
    }

    @Inject(method = "_disableDepthTest", at = @At("TAIL"))
    private static void chaoslib$trackDepthTestDisabled(CallbackInfo ci) {
        ChaosGlStateTracker.depthTest(false);
    }

    @Inject(method = "_depthFunc", at = @At("TAIL"))
    private static void chaoslib$trackDepthFunc(int function, CallbackInfo ci) {
        ChaosGlStateTracker.depthFunc(function);
    }

    @Inject(method = "_depthMask", at = @At("TAIL"))
    private static void chaoslib$trackDepthMask(boolean enabled, CallbackInfo ci) {
        ChaosGlStateTracker.depthMask(enabled);
    }

    @Inject(method = "_enableBlend", at = @At("TAIL"))
    private static void chaoslib$trackBlendEnabled(CallbackInfo ci) {
        ChaosGlStateTracker.blend(true);
    }

    @Inject(method = "_disableBlend", at = @At("TAIL"))
    private static void chaoslib$trackBlendDisabled(CallbackInfo ci) {
        ChaosGlStateTracker.blend(false);
    }

    @Inject(method = "_blendFunc", at = @At("TAIL"))
    private static void chaoslib$trackBlendFunc(int source, int destination, CallbackInfo ci) {
        ChaosGlStateTracker.blendFunc(source, destination);
    }

    @Inject(method = "_blendFuncSeparate", at = @At("TAIL"))
    private static void chaoslib$trackBlendFuncSeparate(int sourceRgb, int destinationRgb, int sourceAlpha, int destinationAlpha, CallbackInfo ci) {
        ChaosGlStateTracker.blendFuncSeparate(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
    }

    @Inject(method = "_enableCull", at = @At("TAIL"))
    private static void chaoslib$trackCullEnabled(CallbackInfo ci) {
        ChaosGlStateTracker.cull(true);
    }

    @Inject(method = "_disableCull", at = @At("TAIL"))
    private static void chaoslib$trackCullDisabled(CallbackInfo ci) {
        ChaosGlStateTracker.cull(false);
    }

    @Inject(method = "_enableScissorTest", at = @At("TAIL"))
    private static void chaoslib$trackScissorEnabled(CallbackInfo ci) {
        ChaosGlStateTracker.scissor(true);
    }

    @Inject(method = "_disableScissorTest", at = @At("TAIL"))
    private static void chaoslib$trackScissorDisabled(CallbackInfo ci) {
        ChaosGlStateTracker.scissor(false);
    }

    @Inject(method = "_viewport", at = @At("TAIL"))
    private static void chaoslib$trackViewport(int x, int y, int width, int height, CallbackInfo ci) {
        ChaosGlStateTracker.viewport(x, y, width, height);
    }
}

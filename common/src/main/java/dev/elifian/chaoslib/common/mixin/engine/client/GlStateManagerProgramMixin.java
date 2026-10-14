package dev.elifian.chaoslib.common.mixin.engine.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GlStateManager.class, remap = false)
abstract class GlStateManagerProgramMixin {
    @Inject(method = "_glUseProgram", at = @At("HEAD"))
    private static void chaoslib$forgetHostBindings(int program, CallbackInfo ci) {
        ChaosGpu.executor().forgetHostBindings();
        ChaosGlInterop.forgetBoundPipeline();
    }

    @WrapOperation(method = "_drawElements", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL11;glDrawElements(IIIJ)V"), require = 0)
    private static void chaoslib$drawPatchesWhenTessellating(int mode, int count, int type, long indices,
            Operation<Void> glDrawElements) {
        glDrawElements.call(ChaosGlInterop.drawMode(mode), count, type, indices);
    }
}

//#file-if MC < 26.3
package dev.elifian.chaoslib.core.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSystem.class)
abstract class RenderSystemFrameMixin {
    @Inject(method = "flipFrame", at = @At("HEAD"), remap = false)
    private static void chaoslib$endGpuFrame(long window, CallbackInfo info) {
        ChaosGpu.onSwap();
    }
}

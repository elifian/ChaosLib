//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererFrameMixin {
    @Inject(method = "endFrame", at = @At("HEAD"))
    private void chaoslib$endGpuFrame(CallbackInfo info) {
        ChaosGpu.onSwap();
    }
}

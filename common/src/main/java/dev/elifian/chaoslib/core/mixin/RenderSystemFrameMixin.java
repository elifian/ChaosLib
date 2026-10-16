package dev.elifian.chaoslib.core.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.core.config.ChaosCoreConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSystem.class)
abstract class RenderSystemFrameMixin {
    @Unique
    private static boolean chaoslib$isBackendSelected;

    @Inject(method = "flipFrame", at = @At("HEAD"))
    private static void chaoslib$endGpuFrame(long window, CallbackInfo info) {
        if (!chaoslib$isBackendSelected) {
            chaoslib$isBackendSelected = true;
            ChaosCoreConfig.apply();
        }
        ChaosGpu.onSwap();
    }
}

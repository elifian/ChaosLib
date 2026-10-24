package dev.elifian.chaoslib.core.mixin;

import dev.elifian.chaoslib.common.tick.ChaosClientTickSpreader;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererTickSpreadMixin {
//#if MC >= 26.3
    //$$ @Inject(method = "extract", at = @At("HEAD"))
//#else
    @Inject(method = "render", at = @At("HEAD"))
//#endif
    private void chaoslib$runDueSpreadTicks(CallbackInfo info) {
        ChaosClientTickSpreader.runDue();
    }
}

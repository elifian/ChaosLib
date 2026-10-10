package dev.elifian.chaoslib.common.mixin.render.client;

import dev.elifian.chaoslib.common.client.block.ChaosAnimatedBlockInteraction;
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
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "pick", at = @At("TAIL"))
    private void pickAnimatedRetainedPart(float partialTicks, CallbackInfo info) {
        ChaosAnimatedBlockInteraction.pickAnimatedRetainedPart(this.minecraft, partialTicks);
    }
}

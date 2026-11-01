package dev.elifian.chaoslib.common.mixin.render.world;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//#if MC < 26.3
import org.spongepowered.asm.mixin.Shadow;
//#endif
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkHostGlobals;
//$$ import org.joml.Matrix4f;
//$$ import org.spongepowered.asm.mixin.injection.ModifyArg;
//#else
import dev.elifian.chaoslib.common.client.block.ChaosAnimatedBlockInteraction;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
//#if MC >= 26.3
    //$$ @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
    //$$ private Matrix4f captureLevelProjection(Matrix4f projection) {
        //$$ ChaosVkHostGlobals.captureProjection(projection);
        //$$ return projection;
    //$$ }
//#else
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "pick", at = @At("TAIL"))
    private void pickAnimatedRetainedPart(float partialTicks, CallbackInfo info) {
        ChaosAnimatedBlockInteraction.pickAnimatedRetainedPart(this.minecraft, partialTicks);
    }
//#endif
}

//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.compat.iris;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.compat.iris.hook.ShadowRendererHooks;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Iris flushes the buffers of this pass after it; lightsOnly is its pass for light-emitting block entities alone.
@Mixin(value = ShadowRenderer.class, remap = false)
abstract class ShadowRendererMixin {
//#if MC >= 1.21.1
    //$$ @Inject(method = "renderBlockEntities", at = @At("HEAD"), remap = false)
    //$$ private void chaoslib$drawRetainedBlocks(RenderBuffers buffers, PoseStack modelView, Camera camera, double cameraX, double cameraY, double cameraZ, float partialTick, boolean hasEntityFrustum, boolean lightsOnly, CallbackInfoReturnable<Integer> info) {
        //$$ if (!lightsOnly) ShadowRendererHooks.drawRetainedBlocks(buffers.bufferSource(), modelView, camera, partialTick);
    //$$ }
//#else
    @Inject(method = "renderBlockEntities", at = @At("HEAD"), remap = false)
    private void chaoslib$drawRetainedBlocks(MultiBufferSource.BufferSource bufferSource, PoseStack modelView, Camera camera, double cameraX, double cameraY, double cameraZ, float partialTick, boolean hasEntityFrustum, boolean lightsOnly, CallbackInfoReturnable<Integer> info) {
        if (!lightsOnly) ShadowRendererHooks.drawRetainedBlocks(bufferSource, modelView, camera, partialTick);
    }
//#endif
}

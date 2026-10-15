package dev.elifian.chaoslib.common.mixin.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.renderer.hook.ChaosRetainedItemRendererHooks;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityWithoutLevelRenderer.class)
abstract class ChaosRetainedItemRendererMixin {
    @Inject(method = "renderByItem", at = @At("HEAD"), cancellable = true)
    private void chaosRenderRetainedBlockItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            CallbackInfo ci
    ) {
        if (ChaosRetainedItemRendererHooks.renderRetainedBlockItem(stack, poseStack, bufferSource, packedLight,
                packedOverlay)) {
            ci.cancel();
        }
    }
}

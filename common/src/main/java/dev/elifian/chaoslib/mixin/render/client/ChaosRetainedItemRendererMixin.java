package dev.elifian.chaoslib.mixin.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.api.renderer.item.ChaosRetainedItemRenderer;
import dev.elifian.chaoslib.engine.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.engine.block.ChaosRetainedAppearanceRegistry;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlock;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws {@link ChaosRetainedBlock} items with their real geo model instead of the flat/blank baked item
 * model. The retained GPU population engine only reaches world instances, so hand/GUI/ground/item-frame
 * contexts need this separate immediate-mode path (see {@link ChaosRetainedItemRenderer}).
 */
@Mixin(BlockEntityWithoutLevelRenderer.class)
abstract class ChaosRetainedItemRendererMixin {
    @Inject(method = "renderByItem", at = @At("HEAD"), cancellable = true)
    private void chaosRenderVolumeBlockItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            CallbackInfo ci
    ) {
        if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof ChaosRetainedBlock volumeBlock)) {
            return;
        }

        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceRegistry.resolve(
                volumeBlock, blockItem.getBlock(), blockItem.getBlock().defaultBlockState());
        if (appearance == null) {
            return;
        }

        ChaosRetainedItemRenderer.render(appearance, poseStack, bufferSource, packedLight, packedOverlay);
        ci.cancel();
    }
}

package dev.elifian.chaoslib.renderer.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.api.renderer.item.ChaosRetainedItemRenderer;
import dev.elifian.chaoslib.engine.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.engine.block.ChaosRetainedAppearanceRegistry;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/**
 * Draws {@link ChaosRetainedBlock} items with their real geo model instead of the flat/blank baked item
 * model. The retained GPU population engine only reaches world instances, so hand/GUI/ground/item-frame
 * contexts need this separate immediate-mode path (see {@link ChaosRetainedItemRenderer}).
 */
@ClientOnly
public final class ChaosRetainedItemRendererHooks {
    private ChaosRetainedItemRendererHooks() {
    }

    /** @return whether the vanilla built-in item render must be cancelled */
    public static boolean renderRetainedBlockItem(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
            return false;
        }

        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceRegistry.resolve(
                retainedBlock, blockItem.getBlock(), blockItem.getBlock().defaultBlockState());
        if (appearance == null) {
            return false;
        }

        ChaosRetainedItemRenderer.render(appearance, poseStack, bufferSource, packedLight, packedOverlay);
        return true;
    }
}

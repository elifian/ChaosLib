package dev.elifian.chaoslib.common.renderer.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.renderer.item.ChaosRetainedItemRenderer;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedAppearanceRegistry;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

@ClientOnly
public final class ChaosRetainedItemRendererHooks {
    private ChaosRetainedItemRendererHooks() {
    }

    public static boolean renderRetainedBlockItem(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem)
                || !(blockItem.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
            return false;
        }

        BlockState state = itemDisplayState(blockItem.getBlock());
        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceRegistry.resolve(retainedBlock,
                blockItem.getBlock(), state);
        if (appearance == null) {
            return false;
        }

        ChaosRetainedItemRenderer.render(
                appearance, retainedBlock.getYawSteps(state), poseStack, bufferSource, packedLight, packedOverlay);
        return true;
    }

    private static BlockState itemDisplayState(Block block) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                : state;
    }
}

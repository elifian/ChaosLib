package dev.elifian.chaoslib.common.renderer.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.renderer.item.ChaosRetainedItemRenderer;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedAppearanceRegistry;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.mixin.render.item.ItemStackRenderStateAccessor;
//#endif
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.item.ItemStackRenderState;
//$$ import net.minecraft.client.renderer.special.SpecialModelRenderer;
//#endif
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
//#if MC >= 26.3
//$$ import java.util.function.Consumer;
//$$ import org.joml.Vector3f;
//$$ import org.joml.Vector3fc;
//$$ import org.jspecify.annotations.Nullable;
//#endif

@ClientOnly
public final class ChaosRetainedItemRendererHooks {
//#if MC >= 26.3
    //$$ private static final Vector3fc[] BLOCK_EXTENTS = {new Vector3f(0.0f, 0.0f, 0.0f), new Vector3f(1.0f, 0.0f, 0.0f), new Vector3f(0.0f, 1.0f, 0.0f), new Vector3f(1.0f, 1.0f, 0.0f), new Vector3f(0.0f, 0.0f, 1.0f), new Vector3f(1.0f, 0.0f, 1.0f), new Vector3f(0.0f, 1.0f, 1.0f), new Vector3f(1.0f, 1.0f, 1.0f)};
//$$
//#endif
    private ChaosRetainedItemRendererHooks() {
    }

//#if MC >= 26.3
    //$$ public static void applyRetainedBlockItem(ItemStackRenderState output, ItemStack stack) {
        //$$ if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
            //$$ return;
        //$$ }
//$$
        //$$ BlockState state = itemDisplayState(blockItem.getBlock());
        //$$ ChaosRetainedAppearance appearance = ChaosRetainedAppearanceRegistry.resolve(retainedBlock, blockItem.getBlock(), state);
        //$$ if (appearance == null) return;
//$$
        //$$ ItemStackRenderStateAccessor access = (ItemStackRenderStateAccessor) output;
        //$$ int layerCount = access.getActiveLayerCount();
        //$$ ItemStackRenderState.LayerRenderState layer = layerCount == 0 ? output.newLayer() : access.getLayers()[layerCount - 1];
        //$$ int yawSteps = retainedBlock.getYawSteps(state);
        //$$ layer.setupSpecialModel(new RetainedBlockItemModel(appearance, yawSteps), null);
        //$$ layer.setExtents(() -> BLOCK_EXTENTS);
        //$$ layer.setUsesBlockLight(true);
        //$$ output.appendModelIdentityElement(appearance);
        //$$ output.appendModelIdentityElement(yawSteps);
        //$$ if (appearance.animation() != null && appearance.animateInHand()) output.setAnimated();
    //$$ }
//$$
    //$$ private record RetainedBlockItemModel(ChaosRetainedAppearance appearance, int yawSteps)
            //$$ implements SpecialModelRenderer<Void> {
        //$$ @Override
        //$$ public void submit(@Nullable Void argument, PoseStack poseStack, MultiBufferSource collector, int packedLight, int packedOverlay, boolean hasFoil, int outlineColor) {
            //$$ ChaosRetainedItemRenderer.render(this.appearance, this.yawSteps, poseStack, collector, packedLight, packedOverlay);
        //$$ }
//$$
        //$$ @Override
        //$$ public void getExtents(Consumer<Vector3fc> output) {
            //$$ for (Vector3fc extent : BLOCK_EXTENTS) output.accept(extent);
        //$$ }
//$$
        //$$ @Override
        //$$ public @Nullable Void extractArgument(ItemStack stack) {
            //$$ return null;
        //$$ }
    //$$ }
//#else
    public static boolean renderRetainedBlockItem(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
            return false;
        }

        BlockState state = itemDisplayState(blockItem.getBlock());
        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceRegistry.resolve(retainedBlock, blockItem.getBlock(), state);
        if (appearance == null) return false;

        int yawSteps = retainedBlock.getYawSteps(state);
        ChaosRetainedItemRenderer.render(appearance, yawSteps, poseStack, bufferSource, packedLight, packedOverlay);
        return true;
    }
//#endif

    private static BlockState itemDisplayState(Block block) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH) : state;
    }
}

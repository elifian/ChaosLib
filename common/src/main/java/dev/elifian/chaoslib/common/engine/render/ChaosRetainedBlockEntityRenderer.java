package dev.elifian.chaoslib.common.engine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//$$ import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
//$$ import net.minecraft.client.renderer.item.ItemStackRenderState;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import net.minecraft.client.renderer.texture.OverlayTexture;
//$$ import net.minecraft.world.phys.Vec3;
//$$ import org.jetbrains.annotations.Nullable;
//#endif

@ClientOnly
//#if MC >= 26.3
//$$ public abstract class ChaosRetainedBlockEntityRenderer<B extends BlockEntity, S> extends ChaosRetainedRenderer<B, S> implements BlockEntityRenderer<B, ChaosRetainedBlockEntityRenderer.RenderState<B>> {
//#else
public abstract class ChaosRetainedBlockEntityRenderer<B extends BlockEntity, S> extends ChaosRetainedRenderer<B, S> implements BlockEntityRenderer<B> {
//#endif
    public boolean hasImmediateAdditions(B blockEntity) {
        return false;
    }

    protected void renderImmediateAdditions(PoseStack poseStack, B blockEntity, S state, MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
    }

    protected final void renderFixedItem(PoseStack poseStack, MultiBufferSource bufferSource, B blockEntity, ItemStack stack, float x, float y, float z, float scale, int packedLight, int packedOverlay) {
        if (stack.isEmpty()) return;
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.scale(scale, scale, scale);
        renderFixedItem(poseStack, bufferSource, blockEntity, stack, packedLight, packedOverlay);
        poseStack.popPose();
    }

//#if MC >= 26.3
    //$$ protected final void renderFixedItem(PoseStack poseStack, MultiBufferSource bufferSource, B blockEntity, ItemStack stack, int packedLight, int packedOverlay) {
        //$$ if (stack.isEmpty()) return;
        //$$ ItemStackRenderState itemState = new ItemStackRenderState();
        //$$ Minecraft.getInstance().getItemModelResolver().updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, blockEntity.getLevel(), null, 0);
        //$$ itemState.submit(poseStack, bufferSource, packedLight, packedOverlay, 0);
    //$$ }
//$$
    //$$ public static final class RenderState<B extends BlockEntity> extends BlockEntityRenderState {
        //$$ private B blockEntity;
        //$$ private float partialTick;
    //$$ }
//$$
    //$$ @Override
    //$$ public final RenderState<B> createRenderState() {
        //$$ return new RenderState<>();
    //$$ }
//$$
    //$$ @Override
    //$$ public final void extractRenderState(B blockEntity, RenderState<B> state, float partialTick, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        //$$ BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPosition, breakProgress);
        //$$ state.blockEntity = blockEntity;
        //$$ state.partialTick = partialTick;
    //$$ }
//$$
    //$$ @Override
    //$$ public final void submit(RenderState<B> state, PoseStack poseStack, MultiBufferSource bufferSource, CameraRenderState camera) {
        //$$ B blockEntity = state.blockEntity;
        //$$ if (hasImmediateAdditions(blockEntity)) {
            //$$ S retainedState = definition().state().apply(blockEntity);
            //$$ renderImmediateAdditions(poseStack, blockEntity, retainedState, bufferSource, state.partialTick, state.lightCoords, OverlayTexture.NO_OVERLAY);
        //$$ }
    //$$ }
//#else
    protected final void renderFixedItem(PoseStack poseStack, MultiBufferSource bufferSource, B blockEntity, ItemStack stack, int packedLight, int packedOverlay) {
        if (stack.isEmpty()) return;
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, packedLight, packedOverlay, poseStack, bufferSource, blockEntity.getLevel(), 0);
    }

    @Override
    public final void render(B blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (hasImmediateAdditions(blockEntity)) {
            S state = definition().state().apply(blockEntity);
            renderImmediateAdditions(poseStack, blockEntity, state, bufferSource, partialTick, packedLight, packedOverlay);
        }
    }
//#endif
}

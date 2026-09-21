package dev.elifian.chaoslib.engine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Retained block-entity definition that can also render a narrow immediate additions pass. Register the
 * same instance in {@code ChaosRetainedBlockEntityRenderers} and as the vanilla BER. The retained engine
 * draws the geo mesh; this BER draws only inventory contents, particles or other non-instanced geometry.
 */
@ClientOnly
public abstract class ChaosRetainedBlockEntityRenderer<B extends BlockEntity, S>
        extends ChaosRetainedRenderer<B, S> implements BlockEntityRenderer<B> {
    /** Cheap gate that avoids state capture when this block currently has no immediate additions. */
    public boolean hasImmediateAdditions(B blockEntity) {
        return false;
    }

    /** Renders non-instanced additions only. Never render the population's base geo mesh here. */
    protected void renderImmediateAdditions(
            PoseStack poseStack,
            B blockEntity,
            S state,
            MultiBufferSource bufferSource,
            float partialTick,
            int packedLight,
            int packedOverlay
    ) {
    }

    /** Renders an item in fixed-display mode inside the caller's current transform. */
    protected final void renderFixedItem(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            B blockEntity,
            ItemStack stack,
            int packedLight,
            int packedOverlay
    ) {
        if (stack.isEmpty()) {
            return;
        }
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, ItemDisplayContext.FIXED, packedLight, packedOverlay,
                poseStack, bufferSource, blockEntity.getLevel(), 0);
    }

    /**
     * Renders an item at a local model-space position. Animated offsets should be derived from the captured
     * immutable state, keeping the retained base model and the immediate addition on the same decision.
     */
    protected final void renderFixedItem(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            B blockEntity,
            ItemStack stack,
            float x,
            float y,
            float z,
            float scale,
            int packedLight,
            int packedOverlay
    ) {
        if (stack.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.scale(scale, scale, scale);
        renderFixedItem(poseStack, bufferSource, blockEntity, stack, packedLight, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public final void render(
            B blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        if (hasImmediateAdditions(blockEntity)) {
            S state = definition().state().apply(blockEntity);
            renderImmediateAdditions(
                    poseStack, blockEntity, state, bufferSource, partialTick, packedLight, packedOverlay);
        }
    }
}

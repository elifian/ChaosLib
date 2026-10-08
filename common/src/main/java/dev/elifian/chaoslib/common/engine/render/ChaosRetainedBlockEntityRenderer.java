package dev.elifian.chaoslib.common.engine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

@ClientOnly
public abstract class ChaosRetainedBlockEntityRenderer<B extends BlockEntity, S>
        extends ChaosRetainedRenderer<B, S> implements BlockEntityRenderer<B> {
    public boolean hasImmediateAdditions(B blockEntity) {
        return false;
    }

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

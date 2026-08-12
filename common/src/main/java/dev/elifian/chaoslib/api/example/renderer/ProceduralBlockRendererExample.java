package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.block.ProceduralBlockEntityExample;
import dev.elifian.chaoslib.api.example.model.ProceduralBlockModelExample;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Renders the procedural example block and the item it carries. */
public final class ProceduralBlockRendererExample extends GeoBlockRenderer<ProceduralBlockEntityExample> {
    private static final float HELD_ITEM_SCALE = 0.5f;
    private static final float HELD_ITEM_REST_Y = 12.0f / 16.0f;
    private static final float HELD_ITEM_TRAVEL = ProceduralBlockModelExample.PLATFORM_TRAVEL / 16.0f;

    public ProceduralBlockRendererExample(BlockEntityRendererProvider.Context context) {
        super(ProceduralBlockModelExample.INSTANCE);
    }

    @Override
    public void rotateBlock(Direction facing, PoseStack poseStack) {
        poseStack.translate(0.0f, 0.5f, 0.0f);
        switch (facing) {
            case DOWN -> poseStack.mulPose(Axis.XP.rotationDegrees(180.0f));
            case NORTH -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            }
            case SOUTH -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            }
            case WEST -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(270.0f));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            }
            case EAST -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            }
            default -> {
            }
        }
        poseStack.translate(0.0f, -0.5f, 0.0f);
    }

    public AABB getRenderBoundingBox(ProceduralBlockEntityExample animatable) {
        return animatable.getRenderBoundingBox();
    }

    @Override
    protected boolean hasStaticAdditionsToRender(ProceduralBlockEntityExample animatable) {
        return !animatable.getHeldStack().isEmpty();
    }

    @Override
    protected void renderModelDataAdditions(PoseStack poseStack, ProceduralBlockEntityExample animatable,
                                            MultiBufferSource bufferSource, float partialTick,
                                            int packedLight, int packedOverlay, boolean frozen) {
        ItemStack stack = animatable.getHeldStack();
        if (stack.isEmpty()) {
            return;
        }

        float progress = animatable.getPlatformProgress(partialTick);
        renderFixedDisplayItem(
                poseStack,
                bufferSource,
                animatable,
                stack,
                0.0f,
                HELD_ITEM_REST_Y + HELD_ITEM_TRAVEL * progress,
                0.0f,
                HELD_ITEM_SCALE,
                packedLight,
                packedOverlay
        );
    }
}

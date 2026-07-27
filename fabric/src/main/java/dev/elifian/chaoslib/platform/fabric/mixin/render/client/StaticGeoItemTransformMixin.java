package dev.elifian.chaoslib.platform.fabric.mixin.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.model.baked.StaticGeoItemPostTransform;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies a static geo model's item centering on Fabric. */
@Mixin(ItemRenderer.class)
abstract class StaticGeoItemTransformMixin {
    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/block/model/ItemTransform;apply(ZLcom/mojang/blaze3d/vertex/PoseStack;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void chaosApplyStaticGeoItemTransform(
            ItemStack stack,
            ItemDisplayContext displayContext,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            BakedModel model,
            CallbackInfo info
    ) {
        if (model instanceof StaticGeoItemPostTransform staticModel) {
            staticModel.applyStaticGeoItemPostTransform(poseStack);
        }
    }
}

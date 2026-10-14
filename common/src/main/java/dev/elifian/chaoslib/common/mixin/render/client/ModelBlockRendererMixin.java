package dev.elifian.chaoslib.common.mixin.render.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererMixin {
    @WrapOperation(
            method = "putQuadData",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData("
//#if MC >= 1.21.1
                            + "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"
                            + "Lnet/minecraft/client/renderer/block/model/BakedQuad;"
                            + "[FFFFF[IIZ)V"
//#else
                            //$$ + "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"
                            //$$ + "Lnet/minecraft/client/renderer/block/model/BakedQuad;"
                            //$$ + "[FFFF[IIZ)V"
//#endif
            )
    )
    private void colourTintQuadData(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            BakedQuad quad,
            float[] brightness,
            float red,
            float green,
            float blue,
//#if MC >= 1.21.1
            float alpha,
//#endif
            int[] lightmap,
            int overlay,
            boolean readExistingColor,
            Operation<Void> putBulkData,
            BlockAndTintGetter level,
            BlockState state,
            BlockPos pos
    ) {
        int tint = ChaosColoredLightVolume.sample(level, pos);
        if (tint != 0xFFFFFF) {
            red *= (float) (tint >> 16 & 0xFF) / 255.0F;
            green *= (float) (tint >> 8 & 0xFF) / 255.0F;
            blue *= (float) (tint & 0xFF) / 255.0F;
        }
//#if MC >= 1.21.1
        putBulkData.call(consumer, pose, quad, brightness, red, green, blue, alpha, lightmap, overlay, readExistingColor);
//#else
        //$$ putBulkData.call(consumer, pose, quad, brightness, red, green, blue, lightmap, overlay,
                //$$ readExistingColor);
//#endif
    }
}

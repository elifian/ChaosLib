package dev.elifian.chaoslib.common.mixin.render.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC >= 26.3
//$$ import com.llamalad7.mixinextras.sugar.Local;
//$$ import com.mojang.blaze3d.vertex.QuadInstance;
//#else
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
//#endif
import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.block.BlockQuadOutput;
//#endif
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererMixin {
//#if MC >= 26.3
    //$$ @WrapOperation(method = "putQuadWithTint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockQuadOutput;" + "put(FFFLnet/minecraft/client/resources/model/geometry/BakedQuad;" + "Lcom/mojang/blaze3d/vertex/QuadInstance;)V"))
    //$$ private void colourTintQuadData(BlockQuadOutput output, float x, float y, float z, BakedQuad quad, QuadInstance instance, Operation<Void> put, @Local(argsOnly = true) BlockAndTintGetter level, @Local(argsOnly = true) BlockState state, @Local(argsOnly = true) BlockPos pos) {
        //$$ int tint = ChaosColoredLightVolume.sample(level, pos);
        //$$ if (tint != 0xFFFFFF) instance.multiplyColor(0xFF000000 | tint);
        //$$ put.call(output, x, y, z, quad, instance);
    //$$ }
//#elseif MC >= 1.21.1
    //$$ @WrapOperation(method = "putQuadData", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(" + "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;" + "Lnet/minecraft/client/renderer/block/model/BakedQuad;" + "[FFFFF[IIZ)V"))
    //$$ private void colourTintQuadData(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue, float alpha, int[] lightmap, int overlay, boolean readExistingColor, Operation<Void> putBulkData, BlockAndTintGetter level, BlockState state, BlockPos pos) {
        //$$ int tint = ChaosColoredLightVolume.sample(level, pos);
        //$$ if (tint != 0xFFFFFF) {
            //$$ red *= (float) (tint >> 16 & 0xFF) / 255.0F;
            //$$ green *= (float) (tint >> 8 & 0xFF) / 255.0F;
            //$$ blue *= (float) (tint & 0xFF) / 255.0F;
        //$$ }
        //$$ putBulkData.call(consumer, pose, quad, brightness, red, green, blue, alpha, lightmap, overlay, readExistingColor);
    //$$ }
//#else
    @WrapOperation(method = "putQuadData", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(" + "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;" + "Lnet/minecraft/client/renderer/block/model/BakedQuad;" + "[FFFF[IIZ)V"))
    private void colourTintQuadData(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue, int[] lightmap, int overlay, boolean readExistingColor, Operation<Void> putBulkData, BlockAndTintGetter level, BlockState state, BlockPos pos) {
        int tint = ChaosColoredLightVolume.sample(level, pos);
        if (tint != 0xFFFFFF) {
            red *= (float) (tint >> 16 & 0xFF) / 255.0F;
            green *= (float) (tint >> 8 & 0xFF) / 255.0F;
            blue *= (float) (tint & 0xFF) / 255.0F;
        }
        putBulkData.call(consumer, pose, quad, brightness, red, green, blue, lightmap, overlay, readExistingColor);
    }
//#endif
}

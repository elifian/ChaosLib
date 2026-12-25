package dev.elifian.chaoslib.common.mixin.render.block;

import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import dev.elifian.chaoslib.common.renderer.hook.BlockEntityRenderDispatcherHooks;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//$$ import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
//#else
import net.minecraft.client.renderer.MultiBufferSource;
//#endif
//#if MC < 26.3
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif

@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherMixin {
//#if MC >= 26.3
    //$$ // A cracked block entity is extracted by ChaosBlockEntityCracks too, which needs the state.
    //$$ @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    //$$ private <E extends BlockEntity> void chaoslib$skipEngineDrawn(E blockEntity, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breakProgress, boolean isGloballyRendered, CallbackInfoReturnable<BlockEntityRenderState> info) {
        //$$ if (breakProgress == null && ChaosBlockEntityVisuals.skipsRenderer(blockEntity)) info.setReturnValue(null);
    //$$ }
//$$
    //$$ @Inject(method = "tryExtractRenderState", at = @At("RETURN"))
    //$$ private <E extends BlockEntity> void recordGeoBlockEntityDispatch(E blockEntity, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breakProgress, boolean isGloballyRendered, CallbackInfoReturnable<BlockEntityRenderState> info) {
        //$$ BlockEntityRenderDispatcherHooks.recordExtraction((BlockEntityRenderDispatcher) (Object) this, blockEntity, isGloballyRendered, info.getReturnValue());
    //$$ }
//#else
    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void cullGeoBlockEntities(E blockEntity, float tickDelta, PoseStack matrices, MultiBufferSource vertexConsumers, CallbackInfo info) {
        if (ChaosBlockEntityVisuals.skipsRenderer(blockEntity) || BlockEntityRenderDispatcherHooks.render((BlockEntityRenderDispatcher) (Object) this, blockEntity, tickDelta, matrices, vertexConsumers)) {
            info.cancel();
        }
    }

    @Inject(method = "renderItem(Lnet/minecraft/world/level/block/entity/BlockEntity;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)Z", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void renderGeoBlockEntityWithChaosDispatch(E blockEntity, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay, CallbackInfoReturnable<Boolean> info) {
        if (BlockEntityRenderDispatcherHooks.renderItem((BlockEntityRenderDispatcher) (Object) this, blockEntity, matrices, vertexConsumers, light, overlay)) {
            info.setReturnValue(false);
        }
    }
//#endif
}

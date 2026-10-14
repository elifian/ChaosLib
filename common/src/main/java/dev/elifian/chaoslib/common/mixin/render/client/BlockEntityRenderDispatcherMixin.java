package dev.elifian.chaoslib.common.mixin.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.renderer.hook.BlockEntityRenderDispatcherHooks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherMixin {
    @Inject(
            method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex" +
                    "/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private <E extends BlockEntity> void cullGeoBlockEntities(
            E blockEntity,
            float tickDelta,
            PoseStack matrices,
            MultiBufferSource vertexConsumers,
            CallbackInfo info
    ) {
        if (BlockEntityRenderDispatcherHooks.render((BlockEntityRenderDispatcher) (Object) this, blockEntity, tickDelta,
                matrices, vertexConsumers)) {
            info.cancel();
        }
    }

    @Inject(
            method = "renderItem(Lnet/minecraft/world/level/block/entity/BlockEntity;Lcom/mojang/blaze3d/vertex" +
                    "/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private <E extends BlockEntity> void renderGeoBlockEntityWithChaosDispatch(
            E blockEntity,
            PoseStack matrices,
            MultiBufferSource vertexConsumers,
            int light,
            int overlay,
            CallbackInfoReturnable<Boolean> info
    ) {
        if (BlockEntityRenderDispatcherHooks.renderItem((BlockEntityRenderDispatcher) (Object) this, blockEntity,
                matrices, vertexConsumers, light, overlay)) {
            info.setReturnValue(false);
        }
    }
}

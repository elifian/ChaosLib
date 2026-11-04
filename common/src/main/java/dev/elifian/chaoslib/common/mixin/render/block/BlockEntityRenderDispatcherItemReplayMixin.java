//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.renderer.item.ChaosItemReplay;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherItemReplayMixin {
    @Inject(method = "setupAndRender", at = @At("HEAD"))
    private static <T extends BlockEntity> void chaosEnterItemReplayScope(BlockEntityRenderer<T> renderer, T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, CallbackInfo info) {
        ChaosItemReplay.enterScope();
    }

    @Inject(method = "setupAndRender", at = @At("RETURN"))
    private static <T extends BlockEntity> void chaosExitItemReplayScope(BlockEntityRenderer<T> renderer, T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, CallbackInfo info) {
        ChaosItemReplay.exitScope();
    }
}

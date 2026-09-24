package dev.elifian.chaoslib.mixin.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.renderer.hook.WorldRendererHooks;
import dev.elifian.chaoslib.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
//#if MC >= 1.21.1
import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class WorldRendererMixin {
    @Inject(method = "renderHitOutline", at = @At("HEAD"), cancellable = true)
    private void suppressRetainedBlockOutline(
            PoseStack poseStack,
            VertexConsumer consumer,
            Entity entity,
            double camX,
            double camY,
            double camZ,
            BlockPos pos,
            BlockState state,
            CallbackInfo info) {
        Minecraft client = Minecraft.getInstance();
        if (state.getBlock() instanceof ChaosRetainedBlock
                && client.getEntityRenderDispatcher().shouldRenderHitBoxes()
                && ChaosLibClientConfig.get().sodium.showBlockZones) {
            info.cancel();
        }
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void beginRenderFrame(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker,
//#else
            //$$ PoseStack poseStack,
            //$$ float partialTick,
            //$$ long finishNanoTime,
//#endif
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
//#if MC >= 1.21.1
            Matrix4f frustumMatrix,
//#endif
            Matrix4f projectionMatrix,
            CallbackInfo info
    ) {
        WorldRendererHooks.beginRenderFrame();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void endRenderFrame(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker,
//#else
            //$$ PoseStack poseStack,
            //$$ float partialTick,
            //$$ long finishNanoTime,
//#endif
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
//#if MC >= 1.21.1
            Matrix4f frustumMatrix,
//#endif
            Matrix4f projectionMatrix,
            CallbackInfo info
    ) {
        WorldRendererHooks.endRenderFrame();
    }
}

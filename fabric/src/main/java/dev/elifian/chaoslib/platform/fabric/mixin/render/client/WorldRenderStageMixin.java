package dev.elifian.chaoslib.platform.fabric.mixin.render.client;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.sugar.Local;
//#endif
import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStage;
import net.minecraft.client.Camera;
//#if MC >= 1.21.1
import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drives ChaosLib's world render stages. */
@Mixin(LevelRenderer.class)
abstract class WorldRenderStageMixin {
    @Inject(
            method = "renderLevel",
            at = @At(value = "CONSTANT", args = "stringValue=blockentities")
    )
    private void chaosAfterEntities(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
            Matrix4f frustumMatrix,
            Matrix4f projectionMatrix,
            CallbackInfo info,
            @Local PoseStack poseStack
//#else
            //$$ PoseStack poseStack,
            //$$ float partialTick,
            //$$ long finishNanoTime,
            //$$ boolean renderBlockOutline,
            //$$ Camera camera,
            //$$ GameRenderer gameRenderer,
            //$$ LightTexture lightTexture,
            //$$ Matrix4f projectionMatrix,
            //$$ CallbackInfo info
//#endif
    ) {
        ChaosWorldRenderStageDispatcher.dispatch(
//#if MC >= 1.21.1
                ChaosWorldRenderStage.AFTER_ENTITIES, projectionMatrix, poseStack, camera,
                deltaTracker.getGameTimeDeltaPartialTick(false));
//#else
                //$$ ChaosWorldRenderStage.AFTER_ENTITIES, projectionMatrix, poseStack, camera, partialTick);
//#endif
    }

    @Inject(
            method = "renderLevel",
            at = @At(value = "CONSTANT", args = "stringValue=destroyProgress")
    )
    private void chaosAfterBlockEntities(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
            Matrix4f frustumMatrix,
            Matrix4f projectionMatrix,
            CallbackInfo info,
            @Local PoseStack poseStack
//#else
            //$$ PoseStack poseStack,
            //$$ float partialTick,
            //$$ long finishNanoTime,
            //$$ boolean renderBlockOutline,
            //$$ Camera camera,
            //$$ GameRenderer gameRenderer,
            //$$ LightTexture lightTexture,
            //$$ Matrix4f projectionMatrix,
            //$$ CallbackInfo info
//#endif
    ) {
        ChaosWorldRenderStageDispatcher.dispatch(
//#if MC >= 1.21.1
                ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES, projectionMatrix, poseStack, camera,
                deltaTracker.getGameTimeDeltaPartialTick(false));
//#else
                //$$ ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES, projectionMatrix, poseStack, camera, partialTick);
//#endif
    }
}

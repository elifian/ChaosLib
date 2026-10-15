package dev.elifian.chaoslib.fabric.mixin.render.client;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.sugar.Local;
//#endif
import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.fabric.hook.WorldRenderStageHooks;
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

@Mixin(LevelRenderer.class)
abstract class WorldRenderStageMixin {
    @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=terrain"))
    private void chaosAfterSky(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
            LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info
//#else
            //$$ PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline,
            //$$ Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix,
            //$$ CallbackInfo info
//#endif
    ) {
//#if MC >= 1.21.1
        WorldRenderStageHooks.afterSky(projectionMatrix, frustumMatrix, null, camera,
                deltaTracker.getGameTimeDeltaPartialTick(false));
//#else
        //$$ WorldRenderStageHooks.afterSky(projectionMatrix, poseStack.last().pose(), poseStack, camera, partialTick);
//#endif
    }

    @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=blockentities"))
    private void chaosAfterEntities(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
            LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info,
            @Local PoseStack poseStack
//#else
            //$$ PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline,
            //$$ Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix,
            //$$ CallbackInfo info
//#endif
    ) {
//#if MC >= 1.21.1
        WorldRenderStageHooks.afterEntities(projectionMatrix, frustumMatrix, poseStack, camera,
                deltaTracker.getGameTimeDeltaPartialTick(false));
//#else
        //$$ WorldRenderStageHooks.afterEntities(projectionMatrix, poseStack.last().pose(), poseStack, camera,
                //$$ partialTick);
//#endif
    }

    @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=destroyProgress"))
    private void chaosAfterBlockEntities(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
            LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info,
            @Local PoseStack poseStack
//#else
            //$$ PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline,
            //$$ Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix,
            //$$ CallbackInfo info
//#endif
    ) {
//#if MC >= 1.21.1
        WorldRenderStageHooks.afterBlockEntities(projectionMatrix, frustumMatrix, poseStack, camera,
                deltaTracker.getGameTimeDeltaPartialTick(false));
//#else
        //$$ WorldRenderStageHooks.afterBlockEntities(projectionMatrix, poseStack.last().pose(), poseStack, camera,
                //$$ partialTick);
//#endif
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void chaosAfterLevel(
//#if MC >= 1.21.1
            DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
            LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info
//#else
            //$$ PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline,
            //$$ Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix,
            //$$ CallbackInfo info
//#endif
    ) {
//#if MC >= 1.21.1
        WorldRenderStageHooks.afterLevel(projectionMatrix, frustumMatrix, null, camera,
                deltaTracker.getGameTimeDeltaPartialTick(false));
//#else
        //$$ WorldRenderStageHooks.afterLevel(projectionMatrix, poseStack.last().pose(), poseStack, camera,
                //$$ partialTick);
//#endif
    }
}

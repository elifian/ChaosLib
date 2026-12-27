//#file-if MC < 26.3
package dev.elifian.chaoslib.fabric.mixin.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.fabric.hook.WorldRenderStageHooks;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#if MC >= 1.21.1
//$$ import com.llamalad7.mixinextras.sugar.Local;
//$$ import net.minecraft.client.DeltaTracker;
//#endif

@Mixin(LevelRenderer.class)
abstract class WorldRenderStageMixin {
//#if MC >= 1.21.1
    //$$ @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=terrain"))
    //$$ private void chaosAfterSky(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info) {
        //$$ WorldRenderStageHooks.afterSky(projectionMatrix, frustumMatrix, null, camera, deltaTracker.getGameTimeDeltaPartialTick(false));
    //$$ }
//$$
    //$$ @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=blockentities"))
    //$$ private void chaosAfterEntities(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info, @Local PoseStack poseStack) {
        //$$ WorldRenderStageHooks.afterEntities(projectionMatrix, frustumMatrix, poseStack, camera, deltaTracker.getGameTimeDeltaPartialTick(false));
    //$$ }
//$$
    //$$ @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=destroyProgress"))
    //$$ private void chaosAfterBlockEntities(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info, @Local PoseStack poseStack) {
        //$$ WorldRenderStageHooks.afterBlockEntities(projectionMatrix, frustumMatrix, poseStack, camera, deltaTracker.getGameTimeDeltaPartialTick(false));
    //$$ }
//$$
    //$$ @Inject(method = "renderLevel", at = @At("RETURN"))
    //$$ private void chaosAfterLevel(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info) {
        //$$ WorldRenderStageHooks.afterLevel(projectionMatrix, frustumMatrix, null, camera, deltaTracker.getGameTimeDeltaPartialTick(false));
    //$$ }
//#else
    @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=terrain"))
    private void chaosAfterSky(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRenderStageHooks.afterSky(projectionMatrix, poseStack.last().pose(), poseStack, camera, partialTick);
    }

    @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=blockentities"))
    private void chaosAfterEntities(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRenderStageHooks.afterEntities(projectionMatrix, poseStack.last().pose(), poseStack, camera, partialTick);
    }

    @Inject(method = "renderLevel", at = @At(value = "CONSTANT", args = "stringValue=destroyProgress"))
    private void chaosAfterBlockEntities(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRenderStageHooks.afterBlockEntities(projectionMatrix, poseStack.last().pose(), poseStack, camera, partialTick);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void chaosAfterLevel(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRenderStageHooks.afterLevel(projectionMatrix, poseStack.last().pose(), poseStack, camera, partialTick);
    }
//#endif
}

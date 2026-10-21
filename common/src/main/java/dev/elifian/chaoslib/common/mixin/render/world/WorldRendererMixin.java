package dev.elifian.chaoslib.common.mixin.render.world;

import com.mojang.blaze3d.vertex.PoseStack;
//#if MC < 26.3
import com.mojang.blaze3d.vertex.VertexConsumer;
//#endif
import dev.elifian.chaoslib.common.client.block.ChaosRetainedBlockZoneDebugRenderer;
import dev.elifian.chaoslib.common.renderer.hook.WorldRendererHooks;
//#if MC < 26.3
import net.minecraft.client.Camera;
//#endif
//#if MC >= 1.21.1 && MC < 26.3
//$$ import net.minecraft.client.DeltaTracker;
//#endif
//#if MC < 26.3
import net.minecraft.client.renderer.GameRenderer;
//#endif
import net.minecraft.client.renderer.LevelRenderer;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.MultiBufferSource;
//$$ import net.minecraft.client.renderer.RenderType;
//$$ import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
//$$ import net.minecraft.client.renderer.state.level.LevelRenderState;
//#else
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
//#endif
//#if MC >= 26.3
//$$ import org.spongepowered.asm.mixin.Final;
//#endif
import org.spongepowered.asm.mixin.Mixin;
//#if MC >= 26.3
//$$ import org.spongepowered.asm.mixin.Shadow;
//#endif
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class WorldRendererMixin {
//#if MC >= 26.3
    //$$ @Shadow
    //$$ @Final
    //$$ private LevelRenderState levelRenderState;
//$$
    //$$ @Inject(method = "render", at = @At("HEAD"))
    //$$ private void beginRenderFrame(CallbackInfo info) {
        //$$ WorldRendererHooks.beginRenderFrame();
    //$$ }
//$$
    //$$ @Inject(method = "render", at = @At("RETURN"))
    //$$ private void endRenderFrame(CallbackInfo info) {
        //$$ WorldRendererHooks.endRenderFrame();
    //$$ }
//$$
    //$$ @Inject(method = "prepareTranslucents", at = @At("TAIL"))
    //$$ private void renderOpaqueStages(CallbackInfo info) {
        //$$ WorldRendererHooks.renderOpaqueStages(this.levelRenderState.cameraRenderState);
    //$$ }
//$$
    //$$ @Inject(method = "executeOutline", at = @At("HEAD"))
    //$$ private void renderLevelEndStage(CallbackInfo info) {
        //$$ WorldRendererHooks.renderLevelEndStage(this.levelRenderState.cameraRenderState);
    //$$ }
//$$
    //$$ @Inject(method = "submitHitOutline", at = @At("HEAD"), cancellable = true)
    //$$ private void suppressRetainedBlockOutline(PoseStack poseStack, MultiBufferSource submitNodeCollector, RenderType renderType, BlockOutlineRenderState state, int color, float width, boolean afterTerrain, CallbackInfo info) {
        //$$ if (ChaosRetainedBlockZoneDebugRenderer.replacesHitOutline(poseStack, submitNodeCollector, renderType, state, color, width)) {
            //$$ info.cancel();
        //$$ }
    //$$ }
//#else
    @Inject(method = "renderHitOutline", at = @At("HEAD"), cancellable = true)
    private void suppressRetainedBlockOutline(PoseStack poseStack, VertexConsumer consumer, Entity entity, double camX, double camY, double camZ, BlockPos pos, BlockState state, CallbackInfo info) {
        if (ChaosRetainedBlockZoneDebugRenderer.replacesHitOutline(poseStack, consumer, camX, camY, camZ, pos, state)) {
            info.cancel();
        }
    }

//#if MC >= 1.21.1
    //$$ @Inject(method = "renderLevel", at = @At("HEAD"))
    //$$ private void beginRenderFrame(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info) {
        //$$ WorldRendererHooks.beginRenderFrame();
    //$$ }
//$$
    //$$ @Inject(method = "renderLevel", at = @At("RETURN"))
    //$$ private void endRenderFrame(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info) {
        //$$ WorldRendererHooks.endRenderFrame();
    //$$ }
//#else
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void beginRenderFrame(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRendererHooks.beginRenderFrame();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void endRenderFrame(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRendererHooks.endRenderFrame();
    }
//#endif
//#endif
}

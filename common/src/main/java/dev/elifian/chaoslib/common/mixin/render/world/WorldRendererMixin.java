package dev.elifian.chaoslib.common.mixin.render.world;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.client.hitbox.ChaosHitboxDebugRenderer;
import dev.elifian.chaoslib.common.renderer.hook.WorldRendererHooks;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#if MC < 26.3
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
//#endif
//#if MC >= 1.21.1 && MC < 26.3
//$$ import net.minecraft.client.DeltaTracker;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.MultiBufferSource;
//$$ import net.minecraft.client.renderer.RenderType;
//$$ import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
//$$ import net.minecraft.client.renderer.state.level.LevelRenderState;
//$$ import org.spongepowered.asm.mixin.Final;
//$$ import org.spongepowered.asm.mixin.Shadow;
//#else
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
//#endif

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
    //$$ @Inject(method = "submitFeatures", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;finalizeGizmoCollection()V"))
    //$$ private void submitRetainedFeatures(LevelRenderState levelRenderState, MultiBufferSource submitNodeCollector, boolean renderOutline, CallbackInfo info) {
        //$$ WorldRendererHooks.submitFeatures(levelRenderState.cameraRenderState, submitNodeCollector);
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
        //$$ if (ChaosHitboxDebugRenderer.replacesHitOutline(poseStack, submitNodeCollector, renderType, state, color, width)) {
            //$$ info.cancel();
        //$$ }
    //$$ }
//#else
    @Inject(method = "renderHitOutline", at = @At("HEAD"), cancellable = true)
    private void suppressRetainedBlockOutline(PoseStack poseStack, VertexConsumer consumer, Entity entity, double camX, double camY, double camZ, BlockPos pos, BlockState state, CallbackInfo info) {
        if (ChaosHitboxDebugRenderer.replacesHitOutline(poseStack, consumer, camX, camY, camZ, pos, state)) {
            info.cancel();
        }
    }
//#endif

//#if MC >= 1.21.1 && MC < 26.3
    //$$ @Inject(method = "renderLevel", at = @At("HEAD"))
    //$$ private void beginRenderFrame(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info) {
        //$$ WorldRendererHooks.beginRenderFrame();
    //$$ }
//$$
    //$$ @Inject(method = "renderLevel", at = @At("RETURN"))
    //$$ private void endRenderFrame(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo info) {
        //$$ WorldRendererHooks.endRenderFrame();
    //$$ }
//#elseif MC < 1.21.1
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void beginRenderFrame(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRendererHooks.beginRenderFrame();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void endRenderFrame(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo info) {
        WorldRendererHooks.endRenderFrame();
    }
//#endif
}

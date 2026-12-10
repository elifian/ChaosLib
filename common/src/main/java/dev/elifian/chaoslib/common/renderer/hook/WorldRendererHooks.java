package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuRenderRuntime;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;
//#if MC >= 26.3
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//$$ import dev.elifian.chaoslib.common.engine.ChaosEngine;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
//$$ import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
//$$ import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
//$$ import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
//$$ import net.minecraft.client.Camera;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.renderer.MultiBufferSource;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import org.joml.Matrix4f;
//#endif

@ClientOnly
public final class WorldRendererHooks {
    private WorldRendererHooks() {
    }

    /** Pose caches live one frame, so a shader pack's shadow pass and the main pass pose each model once. */
    public static void beginRenderFrame() {
        ChaosGpuRenderRuntime.clearFrameCaches();
        ChaosGpuWorldRenderDispatcher.beginWorldRender();
        ChaosBlockEntityRenderFrameClock.beginFrame();
        ChaosEngineConfig.beginFrame();
    }

    public static void endRenderFrame() {
        ChaosGpuWorldRenderDispatcher.endWorldRender();
    }

//#if MC >= 26.3
    //$$ private static final Matrix4f PROJECTION = new Matrix4f();
    //$$ private static final PoseStack POSE_STACK = new PoseStack();
//$$
    //$$ public static void renderOpaqueStages(CameraRenderState camera) {
        //$$ dispatch(ChaosWorldRenderStage.AFTER_SKY, camera);
        //$$ dispatch(ChaosWorldRenderStage.AFTER_ENTITIES, camera);
        //$$ dispatch(ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES, camera);
    //$$ }
//$$
    //$$ public static void renderLevelEndStage(CameraRenderState camera) {
        //$$ dispatch(ChaosWorldRenderStage.AFTER_LEVEL, camera);
    //$$ }
//$$
    //$$ /** Runs while the level collects its features, before the stages: the retained blocks it submits draw this frame. */
    //$$ public static void submitFeatures(CameraRenderState camera, MultiBufferSource collector) {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ PROJECTION.set(ChaosGpu.executor().hostGlobals().projectionMatrix());
        //$$ ChaosEngine.submitBlockScene(new ChaosWorldRenderContext(ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES, PROJECTION, camera.viewRotationMatrix, POSE_STACK, client.gameRenderer.getMainCamera(), camera.cullFrustum, client.getTimer().getGameTimeDeltaPartialTick(false)), collector);
    //$$ }
//$$
    //$$ private static void dispatch(ChaosWorldRenderStage stage, CameraRenderState camera) {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ Camera playerCamera = client.gameRenderer.getMainCamera();
        //$$ float partialTick = client.getTimer().getGameTimeDeltaPartialTick(false);
        //$$ PROJECTION.set(ChaosGpu.executor().hostGlobals().projectionMatrix());
        //$$ ChaosWorldRenderStageDispatcher.dispatch(stage, PROJECTION, camera.viewRotationMatrix, POSE_STACK, playerCamera, camera.cullFrustum, partialTick);
    //$$ }
//#endif
}

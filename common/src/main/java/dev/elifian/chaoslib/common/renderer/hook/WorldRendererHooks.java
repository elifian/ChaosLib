package dev.elifian.chaoslib.common.renderer.hook;

//#if MC >= 26.3
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
//#endif
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.platform.ClientOnly;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
//$$ import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
//#endif
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;
//#if MC >= 26.3
//$$ import net.minecraft.client.Camera;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import org.joml.Matrix4f;
//#endif

@ClientOnly
public final class WorldRendererHooks {
//#if MC >= 26.3
    //$$ private static final Matrix4f PROJECTION = new Matrix4f();
    //$$ private static final PoseStack POSE_STACK = new PoseStack();
//$$
//#endif
    private WorldRendererHooks() {
    }

    public static void beginRenderFrame() {
        ChaosGpuWorldRenderDispatcher.beginWorldRender();
        ChaosBlockEntityRenderFrameClock.beginFrame();
        ChaosEngineConfig.beginFrame();
    }

    public static void endRenderFrame() {
        ChaosGpuWorldRenderDispatcher.endWorldRender();
    }
//#if MC >= 26.3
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
    //$$ private static void dispatch(ChaosWorldRenderStage stage, CameraRenderState camera) {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ Camera playerCamera = client.gameRenderer.getMainCamera();
        //$$ float partialTick = client.getTimer().getGameTimeDeltaPartialTick(false);
        //$$ PROJECTION.set(ChaosGpu.executor().hostGlobals().projectionMatrix());
        //$$ ChaosWorldRenderStageDispatcher.dispatch(stage, PROJECTION, camera.viewRotationMatrix, POSE_STACK, playerCamera, camera.cullFrustum, partialTick);
    //$$ }
//#endif
}

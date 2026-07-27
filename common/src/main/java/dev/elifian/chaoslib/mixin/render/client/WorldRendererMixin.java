package dev.elifian.chaoslib.mixin.render.client;

//#if MC < 1.21.1
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderFrameClock;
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
abstract class WorldRendererMixin {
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
        ChaosGpuWorldRenderDispatcher.beginWorldRender();
        ChaosBlockEntityRenderFrameClock.beginFrame();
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
        ChaosGpuWorldRenderDispatcher.endWorldRender();
    }
}

package dev.elifian.chaoslib.platform.fabric.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStage;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageDispatcher;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;

/** Entry points used by the world render stage mixin, so every injection stays a single call. */
public final class WorldRenderStageHooks {
    private WorldRenderStageHooks() {
    }

    public static void afterEntities(Matrix4f projectionMatrix, PoseStack poseStack, Camera camera, float partialTick) {
        ChaosWorldRenderStageDispatcher.dispatch(ChaosWorldRenderStage.AFTER_ENTITIES, projectionMatrix, poseStack,
                camera, partialTick);
    }

    public static void afterBlockEntities(Matrix4f projectionMatrix, PoseStack poseStack, Camera camera,
            float partialTick) {
        ChaosWorldRenderStageDispatcher.dispatch(ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES, projectionMatrix,
                poseStack, camera, partialTick);
    }
}

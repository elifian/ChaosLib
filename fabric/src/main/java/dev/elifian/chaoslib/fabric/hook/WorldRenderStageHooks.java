package dev.elifian.chaoslib.fabric.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;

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

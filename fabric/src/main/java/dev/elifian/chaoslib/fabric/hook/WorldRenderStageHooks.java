package dev.elifian.chaoslib.fabric.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
import net.minecraft.client.Camera;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public final class WorldRenderStageHooks {
    private WorldRenderStageHooks() {
    }

    public static void afterSky(Matrix4f projectionMatrix, Matrix4f viewMatrix, @Nullable PoseStack poseStack,
                                Camera camera, float partialTick) {
        ChaosWorldRenderStageDispatcher.dispatch(ChaosWorldRenderStage.AFTER_SKY, projectionMatrix, viewMatrix,
                poseStack, camera, partialTick);
    }

    public static void afterEntities(Matrix4f projectionMatrix, Matrix4f viewMatrix, PoseStack poseStack,
                                     Camera camera, float partialTick) {
        ChaosWorldRenderStageDispatcher.dispatch(ChaosWorldRenderStage.AFTER_ENTITIES, projectionMatrix, viewMatrix,
                poseStack, camera, partialTick);
    }

    public static void afterBlockEntities(Matrix4f projectionMatrix, Matrix4f viewMatrix, PoseStack poseStack,
                                          Camera camera, float partialTick) {
        ChaosWorldRenderStageDispatcher.dispatch(ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES, projectionMatrix,
                viewMatrix, poseStack, camera, partialTick);
    }

    public static void afterLevel(Matrix4f projectionMatrix, Matrix4f viewMatrix, @Nullable PoseStack poseStack,
                                  Camera camera, float partialTick) {
        ChaosWorldRenderStageDispatcher.dispatch(ChaosWorldRenderStage.AFTER_LEVEL, projectionMatrix, viewMatrix,
                poseStack, camera, partialTick);
    }
}

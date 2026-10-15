package dev.elifian.chaoslib.common.platform.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.culling.Frustum;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public record ChaosWorldRenderContext(
        ChaosWorldRenderStage stage,
        Matrix4f projectionMatrix,
        Matrix4f viewMatrix,
        @Nullable PoseStack poseStack,
        @Nullable Camera camera,
        @Nullable Frustum frustum,
        float partialTick
) {
}

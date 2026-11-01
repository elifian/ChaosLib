package dev.elifian.chaoslib.common.platform.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.mixin.render.world.WorldRendererAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@ClientOnly
public final class ChaosWorldRenderStageDispatcher {
    private static final List<ChaosWorldRenderStageListener> LISTENERS = new ArrayList<>();

    private ChaosWorldRenderStageDispatcher() {
    }

    public static void addListener(ChaosWorldRenderStageListener listener) {
        LISTENERS.add(listener);
    }

    public static void dispatch(ChaosWorldRenderStage stage, Matrix4f projectionMatrix, Matrix4f viewMatrix, @Nullable PoseStack poseStack, @Nullable Camera camera, @Nullable Frustum frustum, float partialTick) {
        if (LISTENERS.isEmpty()) return;

        ChaosWorldRenderContext context = new ChaosWorldRenderContext(stage, projectionMatrix, viewMatrix, poseStack, camera, frustum, partialTick);
        for (ChaosWorldRenderStageListener listener : LISTENERS) listener.onWorldRenderStage(context);
    }

    public static void dispatch(ChaosWorldRenderStage stage, Matrix4f projectionMatrix, Matrix4f viewMatrix, @Nullable PoseStack poseStack, @Nullable Camera camera, float partialTick) {
        dispatch(stage, projectionMatrix, viewMatrix, poseStack, camera, currentFrustum(), partialTick);
    }

//#if MC >= 26.3
    //$$ @Nullable
    //$$ private static Frustum currentFrustum() {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ if (client.levelRenderer == null) return null;
        //$$ WorldRendererAccessor accessor = (WorldRendererAccessor) client.levelRenderer;
        //$$ return accessor.getLevelRenderState().cameraRenderState.cullFrustum;
    //$$ }
//#else
    @Nullable
    private static Frustum currentFrustum() {
        Minecraft client = Minecraft.getInstance();
        return client.levelRenderer == null ? null : ((WorldRendererAccessor) client.levelRenderer).getFrustum();
    }
//#endif
}

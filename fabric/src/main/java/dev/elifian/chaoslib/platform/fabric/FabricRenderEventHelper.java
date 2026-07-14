package dev.elifian.chaoslib.platform.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.mixin.render.client.WorldRendererAccessor;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStage;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.platform.services.RenderEventHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabric has no per-stage render event, so the stages are cut into {@code LevelRenderer.renderLevel}
 * by our own mixin, which calls {@link #dispatch}.
 */
public final class FabricRenderEventHelper implements RenderEventHelper {
    private static final List<ChaosWorldRenderStageListener> LISTENERS = new ArrayList<>();

    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        LISTENERS.add(listener);
    }

    public static void dispatch(
            ChaosWorldRenderStage stage,
            Matrix4f projectionMatrix,
            @Nullable PoseStack poseStack,
            @Nullable Camera camera,
            float partialTick) {
        if (LISTENERS.isEmpty()) {
            return;
        }

        ChaosWorldRenderContext context = new ChaosWorldRenderContext(
                stage, projectionMatrix, poseStack, camera, currentFrustum(), partialTick);
        for (ChaosWorldRenderStageListener listener : LISTENERS) {
            listener.onWorldRenderStage(context);
        }
    }

    @Nullable
    private static Frustum currentFrustum() {
        Minecraft client = Minecraft.getInstance();
        if (client.levelRenderer == null) {
            return null;
        }

        return ((WorldRendererAccessor) client.levelRenderer).getFrustum();
    }
}

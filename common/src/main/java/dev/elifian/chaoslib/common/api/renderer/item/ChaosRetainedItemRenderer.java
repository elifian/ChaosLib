package dev.elifian.chaoslib.common.api.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.GeoImmediateRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws a {@link ChaosRetainedAppearance} as an item, in hand, on the ground, in frames and GUI slots, with CPU
 * immediate geometry; these draws are one at a time, so the retained engine gains nothing there. Models are cached
 * per id and re-posed between draws, which is safe because every call is on the render thread.
 */
@ClientOnly
@ChaosApi.Since("2.2.0")
public final class ChaosRetainedItemRenderer {
    private static final Map<ResourceLocation, BakedGeoModel> MODEL_CACHE = new ConcurrentHashMap<>();

    private ChaosRetainedItemRenderer() {
    }

    /** Drops cached models so a resource reload picks up edited assets. */
    public static void clearCaches() {
        MODEL_CACHE.clear();
    }

    public static void render(
            ChaosRetainedAppearance appearance,
            int yawSteps,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        BakedGeoModel model = MODEL_CACHE.computeIfAbsent(appearance.model(), GeoModelLoader::load);
        model.resetPose();
        applyPose(model, appearance);

        VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityCutout(appearance.texture()));
        poseStack.pushPose();
        poseStack.translate(0.5d, 0.0d, 0.5d);
        int steps = yawSteps & 3;
        if (steps != 0) {
            poseStack.mulPose(Axis.YP.rotation(steps * ((float) Math.PI * 0.5f)));
        }
        GeoImmediateRenderer.renderModel(model, poseStack, buffer, packedLight, packedOverlay, appearance.tint());
        poseStack.popPose();
    }

    private static void applyPose(BakedGeoModel model, ChaosRetainedAppearance appearance) {
        if (appearance.animation() == null || appearance.clip() == null || !appearance.animateInHand()) {
            return;
        }

        GeoAnimationData animationData = GeoAnimationLoader.load(appearance.animation());
        GeoAnimationData.AnimationClip clip = animationData.get(appearance.clip());
        if (clip == null) {
            return;
        }

        float time = ChaosEngineConfig.currentAnimationSeconds() * appearance.animationSpeed();
        float length = clip.lengthSeconds();
        if (length > 0.0f) {
            if (clip.loop()) {
                time %= length;
                if (time < 0.0f) {
                    time += length;
                }
            } else {
                time = Math.min(Math.max(time, 0.0f), length);
            }
        }

        GeoAnimationRuntime.applyClipPose(animationData, appearance.clip(), time, model.boneIndex()::get);
    }
}

package dev.elifian.chaoslib.common.api.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
 * Draws a {@link ChaosRetainedAppearance} with plain CPU immediate-mode geometry for the contexts the
 * retained GPU population engine cannot reach: item held in hand, sitting on the ground, in an item frame,
 * or in a GUI slot. Those contexts render one item at a time through ordinary {@link PoseStack} transforms,
 * not the batched per-frame world population the engine exists to serve - so there is no population cost
 * to avoid here, and re-walking the bone tree on the CPU is the same amount of work any vanilla block/item
 * model already does.
 *
 * <p>Model data is cached by resource id; the underlying {@link BakedGeoModel} is mutable (bones carry pose
 * state) but every render call happens on the render thread, so re-posing a shared instance between draws
 * is safe. Animation clips are resolved through {@link GeoAnimationLoader}, which caches parsed data itself.
 */
@ClientOnly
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

        GeoAnimationRuntime.applyClipPose(animationData, appearance.clip(), time, model::getBone);
    }
}

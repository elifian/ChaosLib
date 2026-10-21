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
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.util.GeoSubmitRenderer;
//#else
import dev.elifian.chaoslib.common.util.GeoImmediateRenderer;
//#endif
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//#endif
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws a {@link ChaosRetainedAppearance} as an item (hand, ground, frames, GUI) with CPU immediate geometry; these draws
 * come one at a time, so the retained engine gains nothing. Models are cached per id and re-posed between draws, which
 * is safe because every call is on the render thread.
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

    public static void render(ChaosRetainedAppearance appearance, int yawSteps, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BakedGeoModel model = MODEL_CACHE.computeIfAbsent(appearance.model(), GeoModelLoader::load);

        poseStack.pushPose();
        poseStack.translate(0.5d, 0.0d, 0.5d);
        int steps = yawSteps & 3;
        if (steps != 0) {
//#if MC >= 26.3
            //$$ poseStack.rotate(Axis.YP.rotation(steps * ((float) Math.PI * 0.5f)));
//#else
            poseStack.mulPose(Axis.YP.rotation(steps * ((float) Math.PI * 0.5f)));
//#endif
        }
        model.resetPose();
        applyPose(model, appearance);
//#if MC >= 26.3
        //$$ GeoSubmitRenderer.submitModel(bufferSource, poseStack, RenderTypes.entityCutoutCull(appearance.texture()), model, packedLight, packedOverlay, appearance.tint());
//#else
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityCutout(appearance.texture()));
        GeoImmediateRenderer.renderModel(model, poseStack, buffer, packedLight, packedOverlay, appearance.tint());
//#endif
        poseStack.popPose();
    }

    private static void applyPose(BakedGeoModel model, ChaosRetainedAppearance appearance) {
        if (appearance.animation() == null || appearance.clip() == null || !appearance.animateInHand()) return;

        GeoAnimationData animationData = GeoAnimationLoader.load(appearance.animation());
        GeoAnimationData.AnimationClip clip = animationData.get(appearance.clip());
        if (clip == null) return;

        float time = ChaosEngineConfig.currentAnimationSeconds() * appearance.animationSpeed();
        float length = clip.lengthSeconds();
        if (length > 0.0f) {
            if (clip.loop()) {
                time %= length;
                if (time < 0.0f) time += length;
            } else {
                time = Mth.clamp(time, 0.0f, length);
            }
        }

        GeoAnimationRuntime.applyClipPose(animationData, appearance.clip(), time, model.boneIndex()::get);
    }
}

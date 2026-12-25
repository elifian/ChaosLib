package dev.elifian.chaoslib.common.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.renderer.GeoEntityRenderer;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.model.AnimatedBoneSelection;
import dev.elifian.chaoslib.common.model.GeoRenderPolicy;
import dev.elifian.chaoslib.common.model.GeoResourceSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.Set;

public final class GeoEntityRenderPipeline<T extends Entity> {
    public void render(GeoEntityRenderer<T> renderer, T entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        GeoAnimatable animatable = renderer.getAnimatable(entity);
        GeoResourceSet<GeoAnimatable> resources = renderer.getGeoModel().getResourceSet();
        GeoRenderPolicy<GeoAnimatable> renderPolicy = renderer.getGeoModel().getRenderPolicy();
        BakedGeoModel model = renderer.getGeoModel().getBakedModel(resources.getModelResource(animatable));
        ResourceLocation texture = resources.getTextureResource(animatable);
        AnimatedBoneSelection dynamicSelection = renderPolicy.getLiveRenderBones(animatable);
        Set<String> dynamicRenderBones;
        if (dynamicSelection.isAll() || dynamicSelection.isNone()) {
            dynamicRenderBones = null;
        } else {
            Set<String> resolved = dynamicSelection.resolve(model);
            dynamicRenderBones = resolved.isEmpty() ? null : resolved;
        }
        Set<String> emissiveRenderBones = renderPolicy.getResolvedEmissiveBones(animatable, model, dynamicRenderBones);
        int packedOverlay = renderer.getPackedOverlay(entity, 0.0f);
        float renderAlpha = renderer.getRenderAlpha(entity, partialTick);
        renderer.primeResolvedRenderBones(dynamicRenderBones, emissiveRenderBones, dynamicSelection.isAll());

        poseStack.pushPose();
        renderer.preRender(poseStack, entity, model, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, renderAlpha);
        renderer.actuallyRender(poseStack, entity, model, null, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, renderAlpha, texture, entityYaw);
        renderer.postRender(poseStack, entity, model, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, renderAlpha);
        poseStack.popPose();
    }
}

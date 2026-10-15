package dev.elifian.chaoslib.common.engine.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumVisibility;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedEntityRenderer;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

@ClientOnly
public final class ChaosRetainedEntityDispatcher<T extends Entity & ChaosRetainedEntity> extends EntityRenderer<T> {
    public ChaosRetainedEntityDispatcher(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.8f;
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        if (!ChaosShaderPackRendering.isShaderPackActive()) {
            return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ);
        }
        float maxDistance = ChaosEngineConfig.getMaxRenderDistanceBlocks();
        if (entity.distanceToSqr(cameraX, cameraY, cameraZ) > (double) maxDistance * maxDistance) {
            return false;
        }
        ChaosRetainedEntityAppearance appearance = ChaosRetainedEntityManager.currentAppearance(entity);
        if (appearance == null) {
            appearance = ChaosRetainedEntityAppearanceRegistry.resolve(entity);
        }
        AABB bounds = entity.getBoundingBoxForCulling();
        if (appearance != null) {
            double radius = appearance.boundingRadius();
            bounds = bounds.minmax(new AABB(
                    entity.getX() - radius, entity.getY() - radius, entity.getZ() - radius,
                    entity.getX() + radius, entity.getY() + radius, entity.getZ() + radius));
        }
        return frustum.isVisible(bounds) && ChaosSodiumVisibility.isBoxVisible(
                bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
    }

    @Override
    public void render(
            T entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        ChaosRetainedEntityManager.ensureRegistered(entity);
        if (ChaosShaderPackRendering.isShaderPackActive() && !ChaosRetainedEntityManager.drawsWithShaderPack(entity)) {
            ChaosRetainedEntityManager.renderImmediate(entity, partialTick, poseStack, bufferSource, packedLight);
        }
        ChaosRetainedRenderer<Entity, Object> renderer =
                ChaosRetainedEntityRenderers.resolve(entity.getType());
        if (renderer instanceof ChaosRetainedEntityRenderer<?, ?> populationRenderer) {
            @SuppressWarnings("unchecked")
            ChaosRetainedEntityRenderer<T, Object> typed =
                    (ChaosRetainedEntityRenderer<T, Object>) populationRenderer;
            typed.renderAdditions(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }
        if (this.shouldShowName(entity)) {
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        ChaosRetainedEntityAppearance appearance = ChaosRetainedEntityManager.currentAppearance(entity);
        if (appearance == null) {
            appearance = ChaosRetainedEntityAppearanceRegistry.resolve(entity);
        }
        if (appearance == null) {
            throw new IllegalStateException("No population renderer/pass registered for " + entity.getType());
        }
        return appearance.texture();
    }
}

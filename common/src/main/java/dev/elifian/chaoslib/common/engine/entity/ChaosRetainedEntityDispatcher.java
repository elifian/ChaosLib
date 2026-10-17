package dev.elifian.chaoslib.common.engine.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumVisibility;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedEntityRenderer;
import dev.elifian.chaoslib.common.mixin.engine.client.FrustumInvoker;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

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
        double radius = appearance == null ? 0.0 : appearance.boundingRadius();
        AABB box = entity.getBoundingBoxForCulling();
        double minX = Math.min(box.minX, entity.getX() - radius);
        double minY = Math.min(box.minY, entity.getY() - radius);
        double minZ = Math.min(box.minZ, entity.getZ() - radius);
        double maxX = Math.max(box.maxX, entity.getX() + radius);
        double maxY = Math.max(box.maxY, entity.getY() + radius);
        double maxZ = Math.max(box.maxZ, entity.getZ() + radius);
        return isVisible(frustum, minX, minY, minZ, maxX, maxY, maxZ)
                && (ChaosShaderPackRendering.isRenderingShadow()
                || ChaosSodiumVisibility.isBoxVisible(minX, minY, minZ, maxX, maxY, maxZ));
    }

    public boolean drawsOwnShadow(Entity entity) {
        @SuppressWarnings("unchecked")
        T retained = (T) entity;
        ChaosRetainedEntityRenderer<T, Object> renderer = retainedRenderer(retained);
        return ChaosRetainedEntityManager.drawsWithShaderPack(retained)
                && (renderer == null || !renderer.hasImmediateAdditions(retained))
                && !retained.displayFireAnimation() && !this.shouldShowName(retained);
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
        ChaosRetainedEntityRenderer<T, Object> renderer = retainedRenderer(entity);
        if (renderer != null) {
            renderer.renderAdditions(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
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

    @SuppressWarnings("unchecked")
    private static <E extends Entity> @Nullable ChaosRetainedEntityRenderer<E, Object> retainedRenderer(E entity) {
        return ChaosRetainedEntityRenderers.resolve(entity.getType())
                instanceof ChaosRetainedEntityRenderer<?, ?> renderer
                ? (ChaosRetainedEntityRenderer<E, Object>) renderer : null;
    }

    private static boolean isVisible(Frustum frustum, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (frustum.getClass() == Frustum.class) {
            return ((FrustumInvoker) frustum).invokeCubeInFrustum(minX, minY, minZ, maxX, maxY, maxZ);
        }
        return frustum.isVisible(new AABB(minX, minY, minZ, maxX, maxY, maxZ));
    }
}

package dev.elifian.chaoslib.common.engine.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.ChaosApi;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.entity.state.EntityRenderState;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import org.joml.FrustumIntersection;
//#endif
//#if MC < 26.3
import net.minecraft.resources.ResourceLocation;
//#endif

@ClientOnly
//#if MC >= 26.3
//$$ public final class ChaosRetainedEntityDispatcher<T extends Entity & ChaosRetainedEntity> extends EntityRenderer<T, ChaosRetainedEntityDispatcher.RenderState<T>> {
//#else
public final class ChaosRetainedEntityDispatcher<T extends Entity & ChaosRetainedEntity> extends EntityRenderer<T> {
//#endif
    public ChaosRetainedEntityDispatcher(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.8f;
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean shouldRender(T entity, Frustum frustum, double cameraX, double cameraY, double cameraZ, float partialTick) {
//#else
    public boolean shouldRender(T entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
//#endif
        if (!ChaosShaderPackRendering.isShaderPackActive()) {
//#if MC >= 26.3
            //$$ return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ, partialTick);
//#else
            return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ);
//#endif
        }
        float maxDistance = ChaosEngineConfig.getMaxRenderDistanceBlocks();
        if (entity.distanceToSqr(cameraX, cameraY, cameraZ) > (double) maxDistance * maxDistance) return false;
        double radius = boundingRadius(entity);
//#if MC >= 26.3
        //$$ AABB box = this.getBoundingBoxForCulling(entity, partialTick);
//#else
        AABB box = entity.getBoundingBoxForCulling();
//#endif
        double minX = Math.min(box.minX, entity.getX() - radius);
        double minY = Math.min(box.minY, entity.getY() - radius);
        double minZ = Math.min(box.minZ, entity.getZ() - radius);
        double maxX = Math.max(box.maxX, entity.getX() + radius);
        double maxY = Math.max(box.maxY, entity.getY() + radius);
        double maxZ = Math.max(box.maxZ, entity.getZ() + radius);
        return isVisible(frustum, minX, minY, minZ, maxX, maxY, maxZ) && (ChaosShaderPackRendering.isRenderingShadow() || ChaosSodiumVisibility.isBoxVisible(minX, minY, minZ, maxX, maxY, maxZ));
    }

    private double boundingRadius(T entity) {
        ChaosRetainedEntityAppearance appearance = ChaosRetainedEntityManager.currentAppearance(entity);
        if (appearance == null) appearance = ChaosRetainedEntityAppearanceRegistry.resolve(entity);
        return appearance == null ? 0.0 : appearance.boundingRadius();
    }

    public boolean drawsOwnShadow(Entity entity) {
        @SuppressWarnings("unchecked")
        T retained = (T) entity;
        ChaosRetainedEntityRenderer<T, Object> renderer = retainedRenderer(retained);
        return ChaosRetainedEntityManager.drawsWithShaderPack(retained) && (renderer == null || !renderer.hasImmediateAdditions(retained)) && !retained.displayFireAnimation() && !showsName(retained);
    }

    private boolean showsName(T retained) {
//#if MC >= 26.3
        //$$ return this.shouldShowName(retained, this.entityRenderDispatcher.distanceToSqr(retained));
//#else
        return this.shouldShowName(retained);
//#endif
    }

    @SuppressWarnings("unchecked")
    private static <E extends Entity> @Nullable ChaosRetainedEntityRenderer<E, Object> retainedRenderer(E entity) {
        return ChaosRetainedEntityRenderers.resolve(entity.getType()) instanceof ChaosRetainedEntityRenderer<?, ?> renderer ? (ChaosRetainedEntityRenderer<E, Object>) renderer : null;
    }

    private static boolean isVisible(Frustum frustum, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (frustum.getClass() == Frustum.class) {
            return isCubeInFrustum((FrustumInvoker) frustum, minX, minY, minZ, maxX, maxY, maxZ);
        }
        return frustum.isVisible(new AABB(minX, minY, minZ, maxX, maxY, maxZ));
    }

//#if MC >= 26.3
    //$$ private static boolean isCubeInFrustum(FrustumInvoker frustum, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        //$$ int intersection = frustum.invokeCubeInFrustum(minX, minY, minZ, maxX, maxY, maxZ);
        //$$ return intersection == FrustumIntersection.INSIDE || intersection == FrustumIntersection.INTERSECT;
    //$$ }
//$$
    //$$ public static final class RenderState<T extends Entity & ChaosRetainedEntity> extends EntityRenderState {
        //$$ private T entity;
        //$$ private float entityYaw;
        //$$ private float partialTick;
    //$$ }
//$$
    //$$ @Override
    //$$ public RenderState<T> createRenderState() {
        //$$ return new RenderState<>();
    //$$ }
//$$
    //$$ @Override
    //$$ public void extractRenderState(T entity, RenderState<T> state, float partialTick) {
        //$$ super.extractRenderState(entity, state, partialTick);
        //$$ state.entity = entity;
        //$$ state.partialTick = partialTick;
        //$$ state.entityYaw = entity.getYRot(partialTick);
    //$$ }
//$$
    //$$ @Override
    //$$ public void submit(RenderState<T> state, PoseStack poseStack, MultiBufferSource bufferSource, CameraRenderState camera) {
        //$$ T entity = state.entity;
        //$$ ChaosRetainedEntityManager.ensureRegistered(entity);
        //$$ if (ChaosShaderPackRendering.isShaderPackActive() && !ChaosRetainedEntityManager.drawsWithShaderPack(entity)) {
            //$$ ChaosRetainedEntityManager.renderImmediate(entity, state.partialTick, poseStack, bufferSource, state.lightCoords);
        //$$ }
        //$$ ChaosRetainedEntityRenderer<T, Object> renderer = retainedRenderer(entity);
        //$$ if (renderer != null) {
            //$$ renderer.renderAdditions(entity, state.entityYaw, state.partialTick, poseStack, bufferSource, state.lightCoords);
        //$$ }
        //$$ super.submit(state, poseStack, bufferSource, camera);
    //$$ }
//$$
    //$$ @ChaosApi.Since("2.2.0")
    //$$ public AABB renderBounds(Entity entity, float partialTick) {
        //$$ @SuppressWarnings("unchecked")
        //$$ T retained = (T) entity;
        //$$ double radius = boundingRadius(retained);
        //$$ AABB box = this.getBoundingBoxForCulling(retained, partialTick);
        //$$ return new AABB(Math.min(box.minX, retained.getX() - radius), Math.min(box.minY, retained.getY() - radius), Math.min(box.minZ, retained.getZ() - radius), Math.max(box.maxX, retained.getX() + radius), Math.max(box.maxY, retained.getY() + radius), Math.max(box.maxZ, retained.getZ() + radius));
    //$$ }
//#else
    private static boolean isCubeInFrustum(FrustumInvoker frustum, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return frustum.invokeCubeInFrustum(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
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
//#endif

//#if MC < 26.3
    @ChaosApi.Since("2.2.0")
    public AABB renderBounds(Entity entity) {
        @SuppressWarnings("unchecked")
        T retained = (T) entity;
        double radius = boundingRadius(retained);
        AABB box = retained.getBoundingBoxForCulling();
        return new AABB(Math.min(box.minX, retained.getX() - radius), Math.min(box.minY, retained.getY() - radius), Math.min(box.minZ, retained.getZ() - radius), Math.max(box.maxX, retained.getX() + radius), Math.max(box.maxY, retained.getY() + radius), Math.max(box.maxZ, retained.getZ() + radius));
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        ChaosRetainedEntityAppearance appearance = ChaosRetainedEntityManager.currentAppearance(entity);
        if (appearance == null) appearance = ChaosRetainedEntityAppearanceRegistry.resolve(entity);
        if (appearance == null) {
            throw new IllegalStateException("No population renderer/pass registered for " + entity.getType());
        }
        return appearance.texture();
    }
//#endif
}

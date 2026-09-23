package dev.elifian.chaoslib.engine.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.api.iris.IrisCompat;
import dev.elifian.chaoslib.engine.render.ChaosRetainedEntityRenderer;
import dev.elifian.chaoslib.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Vanilla dispatcher adapter for retained entities.
 *
 * <p>The dispatcher still owns labels, shadows and fire overlays, but model geometry is emitted exclusively
 * by {@link ChaosEngineEntityScene}, except while a shader pack is active: then the model is drawn here through
 * {@link ChaosRetainedEntityManager#renderImmediate}, so the pack shades it and casts its shadow. No per-entity model, animation controller or buffer submission occurs here.
 */
@ClientOnly
public final class ChaosRetainedEntityDispatcher<T extends Entity & ChaosRetainedEntity> extends EntityRenderer<T> {
    public ChaosRetainedEntityDispatcher(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.8f;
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
        if (IrisCompat.isShaderPackActive()) {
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
        // super.render() unconditionally builds the entity's display name (and, on Forge/NeoForge, a
        // RenderNameTagEvent around it) before checking whether a name tag is actually shown. That eagerly
        // walks Entity#getDisplayName/createHoverEvent and copies Style/Component for every retained instance
        // every frame, even though population entities almost never have a custom name. Skip the vanilla name
        // tag path entirely unless this entity would actually show one, matching shouldShowName's own contract.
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

package dev.elifian.chaoslib.engine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;

/**
 * Retained entity renderer with an optional immediate additions pass. The base geo mesh remains in the
 * population engine; only effects that cannot be instanced, such as held items or icons, enter vanilla's
 * per-entity callback.
 */
@ClientOnly
public abstract class ChaosRetainedEntityRenderer<E extends Entity, S> extends ChaosRetainedRenderer<E, S> {
    /**
     * Cheap gate evaluated by the vanilla adapter before setting up the additions callback.
     */
    public boolean hasImmediateAdditions(E entity) {
        return false;
    }

    /**
     * Renders non-instanced additions only. Never render the population's base geo mesh here.
     */
    public void renderImmediateAdditions(
            E entity,
            S state,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
    }

    /**
     * Invoked by the dispatcher adapter; public for engine integration, not for direct mod calls.
     */
    public final void renderAdditions(
            E entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        if (hasImmediateAdditions(entity)) {
            S state = definition().state().apply(entity);
            renderImmediateAdditions(entity, state, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }
    }
}

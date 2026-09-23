package dev.elifian.chaoslib.engine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Retained entity renderer with an optional immediate additions pass. The base geo mesh remains in the
 * population engine; only effects that cannot be instanced, such as held items or icons, enter vanilla's
 * per-entity callback.
 */
@ClientOnly
public abstract class ChaosRetainedEntityRenderer<E extends Entity, S> extends ChaosRetainedRenderer<E, S> {
    /** Vanilla's hurt overlay: red at the strength {@code OverlayTexture} mixes it over living entities. */
    public static final int VANILLA_DAMAGE_TINT = 0x4DFF0000;
    /** Vanilla's {@code LivingEntityRenderer.getFlipDegrees}. */
    public static final float VANILLA_DEATH_ROTATION = 90.0f;

    /**
     * Colour mixed over a living entity while it is hurt or dying, as ARGB where alpha is the strength
     * ({@code 0xFF} paints the model solid). Return {@code 0} to disable. Read once per client tick.
     */
    public int damageTint(E entity) {
        return VANILLA_DAMAGE_TINT;
    }

    /**
     * Degrees a dying living entity tips over onto its side, eased in over the first ticks of death like
     * vanilla. Return {@code 0} to keep it upright. Read once per client tick.
     */
    public float deathRotation(E entity) {
        return VANILLA_DEATH_ROTATION;
    }

    /**
     * Opacity in percent: {@code 100} is opaque, {@code 0} invisible, values between are clamped and drawn
     * translucent. Read once per client tick; changing between opaque and translucent moves the entity to
     * a translucent draw, anything else only rewrites its record.
     */
    public int opacity(E entity) {
        return 100;
    }

    /**
     * Shader effect drawn on this entity with its per-entity parameters, or {@code null} for none. Read
     * once per client tick; switching to another effect (or on/off) moves the entity to that effect's
     * draw, changing only the parameters rewrites its record. With a shader pack active the effect's
     * {@link ChaosShaderEffect#fallbackTint} is used instead.
     */
    public ChaosShaderEffect.@Nullable Applied shaderEffect(E entity) {
        return null;
    }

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

package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.engine.render.ChaosMaterial;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Declarative render description of a {@link ChaosRetainedEntity} instance.
 *
 * <p>There is no per-instance renderer callback here: the engine bakes the model and clip once per unique
 * appearance, then every entity sharing it becomes a 112-byte GPU record that the retained engine ticks and
 * draws without any Java-side per-frame work.
 *
 * @param model            geo model resource
 * @param texture          texture resource
 * @param animation        animation resource, or {@code null} for a fixed pose
 * @param clip             animation clip name, or {@code null} for a fixed pose
 * @param animationSpeed   playback multiplier applied to the global engine clock
 * @param boundingRadius   culling sphere radius in blocks, measured from the instance's feet position
 * @param tint             packed RGBA8 tint multiplied into the vertex colour
 * @param phaseByPosition  when true the instance gets a deterministic phase offset derived from its spawn
 *                         position, so a group of identical entities does not animate in lockstep
 * @param transitionTicks  when the instance's clip changes and this is positive, cross-fades the GPU mesh
 *                         from the previous clip to this one over that many ticks instead of jump-cutting;
 *                         {@code 0} keeps the instant switch. See {@link ChaosRetainedEntityManager}.
 */
public record ChaosRetainedEntityAppearance(
        ResourceLocation model,
        ResourceLocation texture,
        ChaosMaterial.Mode materialMode,
        @Nullable ResourceLocation animation,
        @Nullable String clip,
        float animationSpeed,
        float boundingRadius,
        int tint,
        boolean phaseByPosition,
        int transitionTicks
) {
    /** Opaque white tint. */
    public static final int NO_TINT = 0xFFFFFFFF;

    /** Creates a looping animated appearance with default tint and per-spawn-position phase scattering. */
    public static ChaosRetainedEntityAppearance animated(
            ResourceLocation model,
            ResourceLocation texture,
            ResourceLocation animation,
            String clip,
            float boundingRadius
    ) {
        return new ChaosRetainedEntityAppearance(
                model, texture, ChaosMaterial.Mode.CUTOUT, animation, clip,
                1.0f, boundingRadius, NO_TINT, true, 0);
    }

    /** Creates a fixed-pose appearance that still benefits from indirect instanced drawing. */
    public static ChaosRetainedEntityAppearance fixedPose(
            ResourceLocation model,
            ResourceLocation texture,
            float boundingRadius
    ) {
        return new ChaosRetainedEntityAppearance(
                model, texture, ChaosMaterial.Mode.CUTOUT, null, null,
                0.0f, boundingRadius, NO_TINT, false, 0);
    }

    /** Returns a copy that cross-fades into a new clip over {@code transitionTicks} ticks instead of jump-cutting. */
    public ChaosRetainedEntityAppearance withTransitionTicks(int transitionTicks) {
        return new ChaosRetainedEntityAppearance(
                this.model, this.texture, this.materialMode, this.animation, this.clip,
                this.animationSpeed, this.boundingRadius, this.tint, this.phaseByPosition, transitionTicks);
    }
}

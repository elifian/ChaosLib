package dev.elifian.chaoslib.engine.block;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Declarative render description of a {@link ChaosRetainedBlock} state.
 *
 * <p>This is the whole per-block contract. There is no renderer callback, no block entity and no tick: the
 * engine bakes the model and clip once, then every matching block in the world becomes an 80-byte GPU record.
 *
 * @param model            geo model resource
 * @param texture          texture resource
 * @param animation        animation resource, or {@code null} for a fixed pose
 * @param clip             animation clip name, or {@code null} for a fixed pose
 * @param animationSpeed   playback multiplier applied to the global engine clock
 * @param boundingRadius   culling sphere radius in blocks, measured from the block centre
 * @param tint             packed RGBA8 tint multiplied into the vertex colour
 * @param phaseByPosition  when true each block gets a deterministic phase offset derived from its position,
 *                         so a field of identical blocks does not animate in lockstep
 * @param animateInHand    whether {@code ChaosRetainedItemRenderer} plays the clip while held, on the ground,
 *                         in an item frame or in a GUI slot; world rendering always animates regardless of
 *                         this flag. Position/rotation/scale for those item contexts already come from the
 *                         item model's own {@code display} entries, so they are not duplicated here.
 * @param occludesNeighbors whether this appearance is treated as a full opaque unit cube for neighbour face
 *                         culling: a face touching another block whose appearance also sets this is skipped
 *                         entirely instead of drawn. Leave {@code false} for anything that is not a full,
 *                         axis-aligned unit cube (creatures, partial shapes, decorations) - culling a face
 *                         that is not actually fully covered by the neighbour would punch a hole in it.
 */
public record ChaosRetainedAppearance(
        ResourceLocation model,
        ResourceLocation texture,
        @Nullable ResourceLocation animation,
        @Nullable String clip,
        float animationSpeed,
        float boundingRadius,
        int tint,
        boolean phaseByPosition,
        boolean animateInHand,
        boolean occludesNeighbors
) {
    /** Opaque white tint. */
    public static final int NO_TINT = 0xFFFFFFFF;

    /** Creates a looping animated appearance with default tint and per-position phase scattering. */
    public static ChaosRetainedAppearance animated(
            ResourceLocation model,
            ResourceLocation texture,
            ResourceLocation animation,
            String clip,
            float boundingRadius
    ) {
        return new ChaosRetainedAppearance(
                model, texture, animation, clip, 1.0f, boundingRadius, NO_TINT, true, true, false);
    }

    /** Creates a fixed-pose appearance that still benefits from indirect instanced drawing. */
    public static ChaosRetainedAppearance fixedPose(
            ResourceLocation model,
            ResourceLocation texture,
            float boundingRadius
    ) {
        return new ChaosRetainedAppearance(
                model, texture, null, null, 0.0f, boundingRadius, NO_TINT, false, false, false);
    }

    /**
     * Creates a fixed-pose appearance for a full, axis-aligned unit cube model, e.g. voxel-art walls built
     * from many adjacent {@code ChaosRetainedBlock}s. Enables neighbour face culling between instances that
     * both use {@code solidCube}.
     */
    public static ChaosRetainedAppearance solidCube(
            ResourceLocation model,
            ResourceLocation texture,
            float boundingRadius
    ) {
        return new ChaosRetainedAppearance(
                model, texture, null, null, 0.0f, boundingRadius, NO_TINT, false, false, true);
    }
}

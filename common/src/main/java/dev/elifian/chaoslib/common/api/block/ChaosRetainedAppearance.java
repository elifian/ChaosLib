package dev.elifian.chaoslib.common.api.block;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The visuals of a {@link ChaosRetainedBlock} variant: model, texture, optional animation clip and how the
 * engine schedules it. One instance is shared by every block registered with an {@code equals}-identical
 * appearance, so appearances should be cached in a {@code static final} field rather than rebuilt per call.
 *
 * @param model            the {@code .geo.json} model
 * @param texture          the model's texture
 * @param animation        the {@code .animation.json} defining {@code clip}, or {@code null} for a fixed pose
 * @param clip             the animation clip name, or {@code null} for a fixed pose
 * @param animationSpeed   clip cycles per second; for {@link #triggered} appearances, {@code 1 / duration}
 * @param boundingRadius   culling sphere radius in blocks, centred on the instance offset; must enclose the
 *                         model at every scale a {@link ChaosRetainedBlock#getScale} may return
 * @param tint             RGBA8 multiplied into the model, or {@link #NO_TINT}
 * @param phaseByPosition  whether the animation cycle is offset by world position instead of starting at 0
 * @param animateInHand    whether {@code ChaosRetainedItemRenderer} plays the clip while held/displayed
 * @param occludesNeighbors whether this appearance discards faces coincident with an identical neighbour
 * @param triggered        whether the cycle is driven by {@link ChaosRetainedBlock#predictAnimation} instead
 *                         of looping freely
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
        boolean occludesNeighbors,
        boolean triggered
) {
    /** Tint that leaves the model unchanged. */
    public static final int NO_TINT = 0xFFFFFFFF;

    /** A looping animated appearance with no tint. */
    public static ChaosRetainedAppearance animated(
            ResourceLocation model,
            ResourceLocation texture,
            ResourceLocation animation,
            String clip,
            float boundingRadius
    ) {
        return new ChaosRetainedAppearance(
                model, texture, animation, clip, 1.0f, boundingRadius, NO_TINT, true, true, false, false);
    }

    /** An appearance whose cycle is driven by {@link ChaosRetainedBlock#predictAnimation}, e.g. a chest lid. */
    public static ChaosRetainedAppearance triggered(
            ResourceLocation model,
            ResourceLocation texture,
            ResourceLocation animation,
            String clip,
            float durationSeconds,
            float boundingRadius
    ) {
        return new ChaosRetainedAppearance(
                model, texture, animation, clip, 1.0f / Math.max(1.0e-3f, durationSeconds),
                boundingRadius, NO_TINT, false, false, false, true);
    }

    /** A static, unanimated appearance with no tint. */
    public static ChaosRetainedAppearance fixedPose(
            ResourceLocation model,
            ResourceLocation texture,
            float boundingRadius
    ) {
        return new ChaosRetainedAppearance(
                model, texture, null, null, 0.0f, boundingRadius, NO_TINT, false, false, false, false);
    }

    /** A static, unanimated appearance that occludes coincident faces on identical neighbours. */
    public static ChaosRetainedAppearance solidCube(
            ResourceLocation model,
            ResourceLocation texture,
            float boundingRadius
    ) {
        return new ChaosRetainedAppearance(
                model, texture, null, null, 0.0f, boundingRadius, NO_TINT, false, false, true, false);
    }
}

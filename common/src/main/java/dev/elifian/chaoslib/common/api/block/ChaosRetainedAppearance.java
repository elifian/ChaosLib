package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * Model, texture and animation of a {@link ChaosRetainedBlock} variant. Equal appearances share one engine batch;
 * keep them in constants instead of rebuilding them per call.
 *
 * @param animation animation file defining the clip, null for a fixed pose
 * @param clip null for a fixed pose
 * @param animationSpeed clip cycles per second; 1 / duration for triggered appearances
 * @param boundingRadius culling sphere radius in blocks around the instance offset; must enclose the model at every
 *        scale {@link ChaosRetainedBlock#getScale} returns and after {@code root}
 * @param tint RGBA8 multiplied into the model, or {@link #NO_TINT}
 * @param phaseByPosition offsets the animation cycle by world position instead of starting at 0
 * @param animateInHand plays the clip while the item is held or displayed
 * @param occludesNeighbors discards faces that touch an identical neighbour
 * @param triggered the cycle is driven by {@link ChaosRetainedBlock#predictAnimation} instead of looping
 * @param root transform in block units applied to the posed model before scale, yaw and offset, for blocks mounted on
 *        walls or ceilings; the bounding radius must enclose the model after it. Copied on construction, so
 *        equal roots share one batch. {@link #IDENTITY_ROOT} leaves the model in place
 */
@ChaosApi.Since("2.2.0")
public record ChaosRetainedAppearance(ResourceLocation model, ResourceLocation texture, @Nullable ResourceLocation animation, @Nullable String clip, float animationSpeed, float boundingRadius, int tint, boolean phaseByPosition, boolean animateInHand, boolean occludesNeighbors, boolean triggered, Matrix4fc root) {
    /** Tint that leaves the model unchanged. */
    public static final int NO_TINT = 0xFFFFFFFF;

    /** Root that leaves the model unchanged. */
    public static final Matrix4fc IDENTITY_ROOT = new Matrix4f();

    public ChaosRetainedAppearance {
        root = new Matrix4f(root);
    }

    /** Appearance with {@link #IDENTITY_ROOT}. */
    public ChaosRetainedAppearance(ResourceLocation model, ResourceLocation texture, @Nullable ResourceLocation animation, @Nullable String clip, float animationSpeed, float boundingRadius, int tint, boolean phaseByPosition, boolean animateInHand, boolean occludesNeighbors, boolean triggered) {
        this(model, texture, animation, clip, animationSpeed, boundingRadius, tint, phaseByPosition, animateInHand, occludesNeighbors, triggered, IDENTITY_ROOT);
    }

    public static ChaosRetainedAppearance animated(ResourceLocation model, ResourceLocation texture, ResourceLocation animation, String clip, float boundingRadius) {
        return new ChaosRetainedAppearance(model, texture, animation, clip, 1.0f, boundingRadius, NO_TINT, true, true, false, false);
    }

    /** Cycle driven by {@link ChaosRetainedBlock#predictAnimation}, such as a chest lid. */
    public static ChaosRetainedAppearance triggered(ResourceLocation model, ResourceLocation texture, ResourceLocation animation, String clip, float durationSeconds, float boundingRadius) {
        return new ChaosRetainedAppearance(model, texture, animation, clip, 1.0f / Math.max(1.0e-3f, durationSeconds), boundingRadius, NO_TINT, false, false, false, true);
    }

    public static ChaosRetainedAppearance fixedPose(ResourceLocation model, ResourceLocation texture, float boundingRadius) {
        return new ChaosRetainedAppearance(model, texture, null, null, 0.0f, boundingRadius, NO_TINT, false, false, false, false);
    }

    /** Fixed pose that culls faces touching identical neighbours. */
    public static ChaosRetainedAppearance solidCube(ResourceLocation model, ResourceLocation texture, float boundingRadius) {
        return new ChaosRetainedAppearance(model, texture, null, null, 0.0f, boundingRadius, NO_TINT, false, false, true, false);
    }

    public ChaosRetainedAppearance withRoot(Matrix4fc root) {
        return new ChaosRetainedAppearance(this.model, this.texture, this.animation, this.clip, this.animationSpeed, this.boundingRadius, this.tint, this.phaseByPosition, this.animateInHand, this.occludesNeighbors, this.triggered, root);
    }
}

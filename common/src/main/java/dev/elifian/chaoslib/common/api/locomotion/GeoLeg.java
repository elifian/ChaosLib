package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Two-bone leg: the hip and knee bend so the sole reaches the ground and the leg never stretches past its length.
 * Points and directions use the model file's coordinates in pixels; the optional foot bone keeps its animated orientation.
 *
 * @param sole        point under the foot in rest-pose file coordinates; it moves with the foot bone, or else the knee bone
 * @param pole        direction the knee bends towards when the animated leg is straight, in the rest axes of the hip's parent bone
 * @param maxStepUp   highest ground above the entity's feet the leg reaches up to, in blocks
 * @param maxStepDown lowest ground below the entity's feet the leg reaches down to, in blocks
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public record GeoLeg(
        String hipBone,
        String kneeBone,
        @Nullable String footBone,
        Vector3fc sole,
        Vector3fc pole,
        float maxStepUp,
        float maxStepDown
) {
    private static final Vector3fc FORWARD = new Vector3f(0.0f, 0.0f, -1.0f);
    private static final float DEFAULT_STEP_BLOCKS = 1.0f;

    public GeoLeg {
        if (hipBone == null || kneeBone == null || sole == null || pole == null) {
            throw new IllegalArgumentException("Leg bones, sole and pole cannot be null");
        }
        if (pole.lengthSquared() < 1.0e-8f) {
            throw new IllegalArgumentException("Leg pole must not be zero");
        }
        if (!(maxStepUp >= 0.0f) || !(maxStepDown >= 0.0f)) {
            throw new IllegalArgumentException("Leg step range must be non-negative");
        }
        sole = new Vector3f(sole);
        pole = new Vector3f(pole).normalize();
    }

    public static GeoLeg of(String hipBone, String kneeBone, float soleX, float soleY, float soleZ) {
        return new GeoLeg(hipBone, kneeBone, null, new Vector3f(soleX, soleY, soleZ), FORWARD, DEFAULT_STEP_BLOCKS, DEFAULT_STEP_BLOCKS);
    }

    public GeoLeg withFoot(String footBone) {
        return new GeoLeg(this.hipBone, this.kneeBone, footBone, this.sole, this.pole, this.maxStepUp, this.maxStepDown);
    }

    public GeoLeg withPole(float x, float y, float z) {
        return new GeoLeg(this.hipBone, this.kneeBone, this.footBone, this.sole, new Vector3f(x, y, z), this.maxStepUp, this.maxStepDown);
    }

    public GeoLeg withStepRange(float maxStepUp, float maxStepDown) {
        return new GeoLeg(this.hipBone, this.kneeBone, this.footBone, this.sole, this.pole, maxStepUp, maxStepDown);
    }
}

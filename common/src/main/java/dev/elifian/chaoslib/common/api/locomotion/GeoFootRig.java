package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;

import java.util.List;

/**
 * Legs of one model and the pelvis bone that carries them. The pelvis is lowered when a leg cannot reach lower
 * ground, raised when a leg cannot fold further, and optionally tilted to the plane under the feet. A
 * {@link GeoWalkerEntity} moves the pelvis itself and ignores the pelvis range and tilt.
 *
 * @param maxPelvisDrop  how far the pelvis may move down, in blocks
 * @param maxPelvisLift  how far the pelvis may move up, in blocks
 * @param maxTiltDegrees largest pitch and roll of the pelvis towards the ground plane; 0 disables tilting
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public record GeoFootRig(
        String pelvisBone,
        List<GeoLeg> legs,
        float maxPelvisDrop,
        float maxPelvisLift,
        float maxTiltDegrees
) {
    private static final float DEFAULT_PELVIS_DROP = 0.5f;
    private static final float DEFAULT_PELVIS_LIFT = 0.25f;

    public GeoFootRig {
        if (pelvisBone == null || legs == null || legs.isEmpty()) {
            throw new IllegalArgumentException("Foot rig needs a pelvis bone and at least one leg");
        }
        if (!(maxPelvisDrop >= 0.0f) || !(maxPelvisLift >= 0.0f) || !(maxTiltDegrees >= 0.0f) || maxTiltDegrees > 90.0f) {
            throw new IllegalArgumentException("Foot rig pelvis range and tilt must be non-negative, tilt up to 90");
        }
        legs = List.copyOf(legs);
    }

    public static GeoFootRig of(String pelvisBone, GeoLeg... legs) {
        return new GeoFootRig(pelvisBone, List.of(legs), DEFAULT_PELVIS_DROP, DEFAULT_PELVIS_LIFT, 0.0f);
    }

    public GeoFootRig withPelvisRange(float maxPelvisDrop, float maxPelvisLift) {
        return new GeoFootRig(this.pelvisBone, this.legs, maxPelvisDrop, maxPelvisLift, this.maxTiltDegrees);
    }

    public GeoFootRig withMaxTilt(float maxTiltDegrees) {
        return new GeoFootRig(this.pelvisBone, this.legs, this.maxPelvisDrop, this.maxPelvisLift, maxTiltDegrees);
    }
}

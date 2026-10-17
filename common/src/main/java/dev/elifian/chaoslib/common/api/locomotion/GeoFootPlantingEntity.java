package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Entity whose legs are bent onto the ground under each foot after animation. Applies to the retained engine,
 * GeoEntityRenderer and multipart hitboxes.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public interface GeoFootPlantingEntity {
    /** Called often; return a constant held in a static field. */
    GeoFootRig getFootRig();

    /** 1 plants the feet fully, 0 keeps the plain animation, for example while flying. Changes are smoothed. */
    default float getFootPlantingWeight() {
        return 1.0f;
    }
}

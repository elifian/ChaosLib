package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Tolerances used by animated retained-block collision ({@link ChaosRetainedBlock#hasAnimatedCollision}).
 * Values are shared by client and server and must be set identically on both, typically during mod
 * initialisation.
 *
 * @param seamMargin how far each part box is grown when testing occupancy, closing gaps between adjacent bones
 * @param supportTolerance how far below an entity a part may be and still count as ground support
 * @param contactSkin separation kept between an entity and a part after a sweep
 * @param depenetrationRate fraction of an overlap resolved per movement step
 * @param maxDepenetrationStep largest push-out distance applied per movement step, in blocks
 */
@ChaosApi.Since("2.2.0")
public record ChaosRetainedCollisionSettings(double seamMargin, double supportTolerance, double contactSkin, double depenetrationRate, double maxDepenetrationStep) {
    public static final ChaosRetainedCollisionSettings DEFAULT = new ChaosRetainedCollisionSettings(0.05d, 0.05d, 2.0E-3d, 0.2d, 0.05d);

    private static volatile ChaosRetainedCollisionSettings current = DEFAULT;

    public ChaosRetainedCollisionSettings {
        boolean invalidDepenetrationRate = depenetrationRate < 0.0d || depenetrationRate > 1.0d;
        if (seamMargin < 0.0d || supportTolerance < 0.0d || contactSkin < 0.0d || invalidDepenetrationRate || maxDepenetrationStep < 0.0d) {
            throw new IllegalArgumentException("Invalid retained collision settings");
        }
    }

    public static ChaosRetainedCollisionSettings get() {
        return current;
    }

    public static void set(ChaosRetainedCollisionSettings settings) {
        current = settings;
    }
}

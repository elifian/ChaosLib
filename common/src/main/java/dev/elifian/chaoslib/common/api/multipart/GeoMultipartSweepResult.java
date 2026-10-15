package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.phys.Vec3;

/**
 * Contact of a box swept against an oriented part.
 *
 * @param time fraction of the movement at contact, 0-1
 * @param normal unit normal pointing from the part towards the swept box
 */
@ChaosApi.Since("2.2.0")
public record GeoMultipartSweepResult(double time, Vec3 normal) {
    public Vec3 clip(Vec3 movement, double backoff) {
        double allowed = Math.max(0.0d, this.time - backoff);
        return movement.scale(allowed);
    }

    public Vec3 slide(Vec3 movement) {
        double into = movement.dot(this.normal);
        if (into >= 0.0d) {
            return movement;
        }

        return movement.subtract(this.normal.scale(into));
    }
}

package dev.elifian.chaoslib.api.multipart;

import net.minecraft.world.phys.Vec3;

/**
 * Result of sweeping an axis-aligned box against an oriented multipart hitbox.
 *
 * @param time fraction of the swept movement at which contact happens, in {@code [0, 1]}
 * @param normal unit contact normal pointing away from the hitbox, toward the swept box
 */
public record GeoMultipartSweepResult(double time, Vec3 normal) {
    /**
     * Returns the part of the movement that survives this contact, with a small backoff.
     */
    public Vec3 clip(Vec3 movement, double backoff) {
        double allowed = Math.max(0.0d, this.time - backoff);
        return movement.scale(allowed);
    }

    /**
     * Returns the movement component that slides along the contact plane.
     */
    public Vec3 slide(Vec3 movement) {
        double into = movement.dot(this.normal);
        if (into >= 0.0d) {
            return movement;
        }

        return movement.subtract(this.normal.scale(into));
    }
}

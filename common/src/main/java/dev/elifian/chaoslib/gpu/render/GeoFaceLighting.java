package dev.elifian.chaoslib.gpu.render;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.world.phys.Vec3;

/** Computes stable directional light for a rendered geometric face. */
@ClientOnly
public final class GeoFaceLighting {
    public static final float AMBIENT = 0.28f;

    private static final float LIGHT0_WEIGHT = 0.50f;
    private static final float LIGHT1_WEIGHT = 0.22f;

    private GeoFaceLighting() {
    }

    /** Returns ambient plus clamped Lambertian contributions from both level lights. */
    public static float shade(Vec3 normal, Vec3 light0, Vec3 light1) {
        Vec3 unitNormal = normalizeOrZero(normal);
        float direct0 = (float) Math.max(0.0d, unitNormal.dot(normalizeOrZero(light0)));
        float direct1 = (float) Math.max(0.0d, unitNormal.dot(normalizeOrZero(light1)));
        return clamp(AMBIENT + LIGHT0_WEIGHT * direct0 + LIGHT1_WEIGHT * direct1);
    }

    private static Vec3 normalizeOrZero(Vec3 vector) {
        double lengthSquared = vector.lengthSqr();
        return lengthSquared < 1.0E-12d ? Vec3.ZERO : vector.scale(1.0d / Math.sqrt(lengthSquared));
    }

    private static float clamp(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}

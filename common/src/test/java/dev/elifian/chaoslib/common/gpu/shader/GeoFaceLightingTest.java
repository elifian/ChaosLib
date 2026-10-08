package dev.elifian.chaoslib.common.gpu.shader;

import dev.elifian.chaoslib.common.gpu.render.GeoFaceLighting;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GeoFaceLightingTest {
    private static final float EPSILON = 1.0e-5f;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 DOWN = new Vec3(0, -1, 0);

    @Test
    void faceTowardBothLights() {
        assertEquals(1.0f, GeoFaceLighting.shade(UP, UP, UP), EPSILON);
    }

    @Test
    void faceAwayFromLights() {
        assertEquals(0.28f, GeoFaceLighting.shade(DOWN, UP, UP), EPSILON);
    }

    @Test
    void sideFaceAtAngle() {
        assertEquals(0.633553f, GeoFaceLighting.shade(new Vec3(1, 0, 0), new Vec3(1, 1, 0), UP), EPSILON);
    }

    @Test
    void vectorLengthIgnored() {
        assertEquals(0.78f, GeoFaceLighting.shade(new Vec3(0, 4, 0), new Vec3(0, 2, 0), Vec3.ZERO), EPSILON);
    }
}

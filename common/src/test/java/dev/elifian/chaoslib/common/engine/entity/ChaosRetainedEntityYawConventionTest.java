package dev.elifian.chaoslib.common.engine.entity;

import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartServerAnimationRuntime;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosRetainedEntityYawConventionTest {
    @Test
    void yawZeroFacesBackwards() {
        Vector3f point = GeoMultipartServerAnimationRuntime.rootTransform(0.0, 0.0, 0.0, 0.0f)
                .transformPosition(new Vector3f(0.0f, 0.0f, 1.0f));

        assertEquals(0.0f, point.x, 1.0e-6f);
        assertEquals(0.0f, point.y, 1.0e-6f);
        assertEquals(-1.0f, point.z, 1.0e-6f);
    }

    @Test
    void yawNinetyTurnsXToMinusZ() {
        Vector3f point = GeoMultipartServerAnimationRuntime.rootTransform(0.0, 0.0, 0.0, 90.0f)
                .transformPosition(new Vector3f(1.0f, 0.0f, 0.0f));

        assertEquals(0.0f, point.x, 1.0e-6f);
        assertEquals(0.0f, point.y, 1.0e-6f);
        assertEquals(-1.0f, point.z, 1.0e-6f);
    }

    @Test
    void pitchNinetyTurnsYToZ() {
        Vector3f point = GeoMultipartServerAnimationRuntime.rootTransform(0.0, 0.0, 0.0, 180.0f, 90.0f)
                .transformPosition(new Vector3f(0.0f, 1.0f, 0.0f));

        assertEquals(0.0f, point.x, 1.0e-6f);
        assertEquals(0.0f, point.y, 1.0e-6f);
        assertEquals(1.0f, point.z, 1.0e-6f);
    }

    @Test
    void rootTranslatesToWorld() {
        Vector3f point = GeoMultipartServerAnimationRuntime.rootTransform(10.0, 64.0, -3.0, 180.0f)
                .transformPosition(new Vector3f(1.0f, 2.0f, 3.0f));

        assertEquals(11.0f, point.x, 1.0e-5f);
        assertEquals(66.0f, point.y, 1.0e-5f);
        assertEquals(0.0f, point.z, 1.0e-5f);
    }
}

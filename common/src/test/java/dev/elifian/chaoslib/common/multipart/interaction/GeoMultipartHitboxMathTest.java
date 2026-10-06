package dev.elifian.chaoslib.common.multipart.interaction;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartSweepResult;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartHitboxMathTest {
    private static final double EPSILON = 1.0e-6;

    @Test
    void topFaceSupport() {
        GeoMultipartHitboxMath.SupportSurface support = support(GeoTrackedBonePose.IDENTITY, 0.0, 1.42, 0.0, 0.0).orElseThrow();

        assertEquals(0.02, support.descent(), EPSILON);
        assertEquals(1.0, support.normal().y, EPSILON);
    }

    @Test
    void sideIsNotSupport() {
        assertTrue(support(GeoTrackedBonePose.IDENTITY, 0.8, 0.0, 0.0, 0.0).isEmpty());
    }

    @Test
    void tiltedFaceSupport() {
        GeoMultipartHitboxMath.SupportSurface support = support(rollZ(30.0), -0.71971143, 1.24657676, 0.0, 0.0).orElseThrow();

        assertEquals(0.01154701, support.descent(), 1.0e-5);
        assertEquals(-0.5, support.normal().x, EPSILON);
        assertEquals(0.8660254, support.normal().y, EPSILON);
        assertEquals(0.0, support.normal().z, EPSILON);
    }

    @Test
    void penetrationAllowance() {
        GeoTrackedBonePose pose = rollZ(30.0);

        assertTrue(support(pose, -0.69971143, 1.21193574, 0.0, 0.0).isEmpty());
        assertEquals(-0.03464102, support(pose, -0.69971143, 1.21193574, 0.0, 0.08).orElseThrow().descent(), 1.0e-5);
    }

    @Test
    void rotatedBoxEnds() {
        GeoTrackedBonePose pose = rollZ(30.0);

        assertTrue(GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(
                pose, 0.5, 2.0, 0.5, new Vec3(-0.49, 0.848705, 0.0), 0.01, 0.01, 0.01));
        assertTrue(GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(
                pose, 0.5, 2.0, 0.5, new Vec3(0.49, -0.848705, 0.0), 0.01, 0.01, 0.01));
        assertFalse(GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(
                pose, 0.5, 2.0, 0.5, new Vec3(-0.55, 0.952628, 0.0), 0.01, 0.01, 0.01));
    }

    @Test
    void sweepStopsAtFace() {
        GeoMultipartSweepResult hit = sweep(new Vec3(1.2, 0.0, 0.0), new Vec3(-0.4, 0.0, 0.0)).orElseThrow();

        assertEquals(0.5, hit.time(), EPSILON);
        assertEquals(1.0, hit.normal().x, EPSILON);
    }

    @Test
    void overlapBlocksOnlyInward() {
        Vec3 center = new Vec3(0.99, 0.0, 0.0);

        assertTrue(sweep(center, new Vec3(-0.1, 0.0, 0.0)).isPresent());
        assertTrue(sweep(center, new Vec3(0.1, 0.0, 0.0)).isEmpty());
        assertTrue(sweep(center, new Vec3(0.0, 0.0, 0.1)).isEmpty());
    }

    @Test
    void touchingBlocksOnlyInward() {
        Vec3 center = new Vec3(1.0, 0.0, 0.0);

        assertTrue(sweep(center, new Vec3(-0.2, 0.0, 0.0)).isPresent());
        assertTrue(sweep(center, new Vec3(0.2, 0.0, 0.0)).isEmpty());
    }

    @Test
    void sweepHitsRotatedCorner() {
        GeoTrackedBonePose pose = yawY(45.0);
        Vec3 start = new Vec3(-1.5, 0.0, 0.0);

        assertFalse(GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(pose, 1.0, 1.0, 1.0, start, 0.3, 0.9, 0.3));
        GeoMultipartSweepResult hit = GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(
                pose, 1.0, 1.0, 1.0, start, 0.3, 0.9, 0.3, new Vec3(3.0, 0.0, 0.0)).orElseThrow();

        assertEquals(0.164298, hit.time(), 1.0e-5);
        assertEquals(-1.0, hit.normal().x, EPSILON);
    }

    @Test
    void penetrationDepth() {
        Vec3 push = GeoMultipartHitboxMath.penetrationVector(
                GeoTrackedBonePose.IDENTITY, 1.0, 1.0, 1.0, new Vec3(0.9, 0.0, 0.0), 0.5, 0.5, 0.5);

        assertEquals(0.1, push.x, EPSILON);
        assertEquals(0.0, push.y, EPSILON);
        assertEquals(0.0, push.z, EPSILON);
    }

    @Test
    void penetrationZeroApart() {
        Vec3 center = new Vec3(1.1, 0.0, 0.0);

        assertFalse(GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(yawY(45.0), 1.0, 1.0, 1.0, center, 0.3, 0.9, 0.3));
        assertEquals(Vec3.ZERO, GeoMultipartHitboxMath.penetrationVector(yawY(45.0), 1.0, 1.0, 1.0, center, 0.3, 0.9, 0.3));
    }

    @Test
    void surfaceDeltaTranslates() {
        Vec3 delta = GeoMultipartHitboxMath.surfaceDeltaAtWorldPoint(
                GeoTrackedBonePose.IDENTITY,
                GeoTrackedBonePose.atPosition(new Vec3(0.4, 0.2, -0.3)),
                1.0, 1.0, 1.0,
                new Vec3(0.5, 0.5, 0.0));

        assertEquals(0.4, delta.x, EPSILON);
        assertEquals(0.2, delta.y, EPSILON);
        assertEquals(-0.3, delta.z, EPSILON);
    }

    @Test
    void surfaceDeltaRotates() {
        Vec3 inside = GeoMultipartHitboxMath.surfaceDeltaAtWorldPoint(
                GeoTrackedBonePose.IDENTITY, yawY(90.0), 1.0, 1.0, 1.0, new Vec3(0.5, 0.0, 0.0));
        Vec3 clamped = GeoMultipartHitboxMath.surfaceDeltaAtWorldPoint(
                GeoTrackedBonePose.IDENTITY, yawY(90.0), 1.0, 1.0, 1.0, new Vec3(2.0, 0.0, 0.0));

        assertEquals(-0.5, inside.x, EPSILON);
        assertEquals(-0.5, inside.z, EPSILON);
        assertEquals(-0.5, clamped.x, EPSILON);
        assertEquals(-0.5, clamped.z, EPSILON);
    }

    @Test
    void rotatedContainsPoint() {
        assertTrue(GeoMultipartHitboxMath.containsPoint(yawY(45.0), 1.0, 1.0, 1.0, new Vec3(0.6, 0.0, 0.0)));
        assertFalse(GeoMultipartHitboxMath.containsPoint(yawY(45.0), 1.0, 1.0, 1.0, new Vec3(0.8, 0.0, 0.0)));
    }

    @Test
    void raycastRotatedBox() {
        Vec3 hit = GeoMultipartHitboxMath.raycast(
                yawY(90.0), 2.0, 1.0, 1.0, new Vec3(-2.0, 0.0, 0.0), new Vec3(2.0, 0.0, 0.0)).orElseThrow();

        assertEquals(-0.5, hit.x, EPSILON);
        assertEquals(0.0, hit.y, EPSILON);
        assertEquals(0.0, hit.z, EPSILON);
    }

    private static Optional<GeoMultipartHitboxMath.SupportSurface> support(
            GeoTrackedBonePose pose, double x, double y, double z, double maxPenetration) {
        return GeoMultipartHitboxMath.findSupportSurface(
                pose, 1.0, 1.0, 1.0, new Vec3(x, y, z), 0.3, 0.9, 0.3, 0.05, 0.1, maxPenetration);
    }

    private static Optional<GeoMultipartSweepResult> sweep(Vec3 center, Vec3 movement) {
        return GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(
                GeoTrackedBonePose.IDENTITY, 1.0, 1.0, 1.0, center, 0.5, 0.5, 0.5, movement);
    }

    private static GeoTrackedBonePose rollZ(double degrees) {
        return new GeoTrackedBonePose(Vec3.ZERO, new Quaternionf().rotateZ((float) Math.toRadians(degrees)));
    }

    private static GeoTrackedBonePose yawY(double degrees) {
        return new GeoTrackedBonePose(Vec3.ZERO, new Quaternionf().rotateY((float) Math.toRadians(degrees)));
    }
}

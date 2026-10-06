package dev.elifian.chaoslib.common.multipart.collision;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartSlopeTest {
    @Test
    void standableLimit() {
        assertTrue(GeoMultipartCollisionSolver.isStandableSlope(45.0, normal(45.0)));
        assertTrue(GeoMultipartCollisionSolver.isStandableSlope(45.0, normal(50.0)));
        assertFalse(GeoMultipartCollisionSolver.isStandableSlope(45.0, normal(53.0)));
        assertFalse(GeoMultipartCollisionSolver.isStandableSlope(45.0, normal(75.0)));
        assertTrue(GeoMultipartCollisionSolver.isStandableSlope(80.0, normal(75.0)));
    }

    @Test
    void uphillTurnsDownhill() {
        Vec3 slide = GeoMultipartCollisionSolver.projectMovementDownSlope(new Vec3(0.2, 0.0, 0.0), normal(30.0), 0.08, 0.35);

        assertVec(-0.069282, -0.04, 0.0, slide);
    }

    @Test
    void slideSpeedCapped() {
        Vec3 slide = GeoMultipartCollisionSolver.projectMovementDownSlope(new Vec3(-0.259808, -0.15, 0.0), normal(30.0), 0.08, 0.35);

        assertVec(-0.303109, -0.175, 0.0, slide);
    }

    @Test
    void lateralKept() {
        Vec3 slide = GeoMultipartCollisionSolver.projectMovementDownSlope(new Vec3(0.0, 0.0, 0.1), normal(30.0), 0.08, 0.35);

        assertVec(-0.069282, -0.04, 0.1, slide);
    }

    @Test
    void jumpDropsUphill() {
        Vec3 jump = GeoMultipartCollisionSolver.preserveJumpWhileRejectingUphillMovement(new Vec3(0.2, 0.42, 0.1), normal(30.0), 0.35);

        assertVec(0.0, 0.42, 0.1, jump);
    }

    @Test
    void jumpCapsDownhill() {
        Vec3 slow = GeoMultipartCollisionSolver.preserveJumpWhileRejectingUphillMovement(new Vec3(-0.2, 0.42, 0.0), normal(30.0), 0.35);
        Vec3 fast = GeoMultipartCollisionSolver.preserveJumpWhileRejectingUphillMovement(new Vec3(-0.5, 0.42, 0.0), normal(30.0), 0.35);

        assertVec(-0.2, 0.42, 0.0, slow);
        assertVec(-0.35, 0.42, 0.0, fast);
    }

    @Test
    void slideSpeedAccumulates() {
        assertEquals(0.08, GeoMultipartPhysics.nextSlideSpeed(0.0, 0.0, 0.08, 0.35), 1.0e-9);
        assertEquals(0.16, GeoMultipartPhysics.nextSlideSpeed(0.08, 0.04, 0.08, 0.35), 1.0e-9);
        assertEquals(0.18, GeoMultipartPhysics.nextSlideSpeed(0.02, 0.1, 0.08, 0.35), 1.0e-9);
    }

    @Test
    void nextSlideSpeedCapped() {
        assertEquals(0.35, GeoMultipartPhysics.nextSlideSpeed(0.16, 0.1, 0.3, 0.35), 1.0e-9);
    }

    @Test
    void stepUphillOnly() {
        Vec3 slope = normal(30.0);

        assertTrue(GeoMultipartCollisionSolver.allowsStepDirection(true, slope, new Vec3(0.2, 0.0, 0.0)));
        assertFalse(GeoMultipartCollisionSolver.allowsStepDirection(true, slope, new Vec3(-0.2, 0.0, 0.0)));
        assertTrue(GeoMultipartCollisionSolver.allowsStepDirection(false, slope, new Vec3(-0.2, 0.0, 0.0)));
    }

    @Test
    void flatStepAnyDirection() {
        assertTrue(GeoMultipartCollisionSolver.allowsStepDirection(true, normal(0.0), new Vec3(-0.2, 0.0, 0.0)));
    }

    private static Vec3 normal(double slopeDegrees) {
        double radians = Math.toRadians(slopeDegrees);
        return new Vec3(-Math.sin(radians), Math.cos(radians), 0.0);
    }

    private static void assertVec(double x, double y, double z, Vec3 actual) {
        assertEquals(x, actual.x, 1.0e-6);
        assertEquals(y, actual.y, 1.0e-6);
        assertEquals(z, actual.z, 1.0e-6);
    }
}

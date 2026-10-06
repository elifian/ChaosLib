package dev.elifian.chaoslib.common.api.multipart;

import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartPartStateTest {
    @Test
    void broadPhaseMargin() {
        TestState state = new TestState(
                GeoTrackedBonePose.IDENTITY,
                GeoTrackedBonePose.IDENTITY,
                new AABB(0.0d, 0.0d, 0.0d, 1.0d, 1.0d, 1.0d)
        );
        AABB box = new AABB(1.1d, 0.0d, 0.0d, 2.0d, 1.0d, 1.0d);

        assertFalse(state.enclosingBoxIntersects(box, 0.0d));
        assertTrue(state.enclosingBoxIntersects(box, 0.11d));
    }

    @Test
    void poseDelta() {
        TestState state = new TestState(
                new GeoTrackedBonePose(4.0d, 5.0d, 6.0d, 0.0f, 0.0f, 0.0f, 1.0f),
                new GeoTrackedBonePose(1.0d, 2.0d, 3.0d, 0.0f, 0.0f, 0.0f, 1.0f),
                new AABB(0.0d, 0.0d, 0.0d, 1.0d, 1.0d, 1.0d)
        );

        assertEquals(3.0d, state.deltaX());
        assertEquals(3.0d, state.deltaY());
        assertEquals(3.0d, state.deltaZ());
    }

    @Test
    void localOffsetRotates() {
        float halfSqrtTwo = (float) Math.sqrt(0.5d);
        GeoTrackedBonePose pose = new GeoTrackedBonePose(10.0d, 20.0d, 30.0d, 0.0f, halfSqrtTwo, 0.0f, halfSqrtTwo);

        GeoTrackedBonePose offset = pose.withLocalOffset(2.0d, 3.0d, 4.0d);

        assertEquals(14.0d, offset.x(), 1.0e-5d);
        assertEquals(23.0d, offset.y(), 1.0e-5d);
        assertEquals(28.0d, offset.z(), 1.0e-5d);
    }

    private record TestState(
            GeoTrackedBonePose pose,
            GeoTrackedBonePose previousPose,
            AABB enclosingBox
    ) implements GeoMultipartPartState {
        @Override
        public GeoEntityPart<?> part() {
            return null;
        }
    }
}

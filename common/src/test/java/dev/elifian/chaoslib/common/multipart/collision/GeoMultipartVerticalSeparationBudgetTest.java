package dev.elifian.chaoslib.common.multipart.collision;

import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GeoMultipartVerticalSeparationBudgetTest {
    @Test
    void smallRiseFindsNothing() {
        assertEquals(0.0, separation(0.1), 1.0e-9);
    }

    @Test
    void riseBisectsToSurface() {
        assertEquals(0.153125, separation(0.2), 1.0e-9);
    }

    private static double separation(double maxRise) {
        AABB rider = new AABB(-0.3, 0.85, -0.3, 0.3, 2.65, 0.3);
        return GeoMultipartCollisionSolver.resolveVerticalSeparation(new Cube(cube()), rider, maxRise);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static GeoEntityPart<?> cube() {
        return new GeoEntityPart(null, "cube", 2.0f, 2.0f, 2.0f);
    }

    private record Cube(GeoEntityPart<?> part) implements GeoMultipartPartState {
        @Override
        public GeoTrackedBonePose pose() {
            return GeoTrackedBonePose.IDENTITY;
        }

        @Override
        public GeoTrackedBonePose previousPose() {
            return GeoTrackedBonePose.IDENTITY;
        }

        @Override
        public AABB enclosingBox() {
            return new AABB(-1.0, -1.0, -1.0, 1.0, 1.0, 1.0);
        }
    }
}

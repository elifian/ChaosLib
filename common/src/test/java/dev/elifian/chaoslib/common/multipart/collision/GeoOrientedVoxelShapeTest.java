package dev.elifian.chaoslib.common.multipart.collision;

import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GeoOrientedVoxelShapeTest {
    @Test
    void stopsAtFace() {
        GeoOrientedVoxelShape shape = cubeAt(0.0, 0.0, 0.0);
        AABB player = new AABB(0.7, -0.9, -0.3, 1.3, 0.9, 0.3);

        assertEquals(-0.1999999, shape.collide(Direction.Axis.X, player, -1.0), 1.0e-9);
    }

    @Test
    void embeddedBlocksIngress() {
        GeoOrientedVoxelShape shape = cubeAt(0.2, 0.9, 0.0);
        AABB player = new AABB(0.5, 0.0, -0.3, 1.1, 1.8, 0.3);

        assertEquals(0.0, shape.collide(Direction.Axis.X, player, -5.0), 0.0);
    }

    @Test
    void embeddedMayEscape() {
        GeoOrientedVoxelShape shape = cubeAt(0.2, 0.9, 0.0);
        AABB player = new AABB(0.5, 0.0, -0.3, 1.1, 1.8, 0.3);

        assertEquals(5.0, shape.collide(Direction.Axis.X, player, 5.0), 0.0);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static GeoOrientedVoxelShape cubeAt(double x, double y, double z) {
        GeoEntityPart part = new GeoEntityPart(null, "cube", 1.0f, 1.0f, 1.0f);
        return new GeoOrientedVoxelShape(new Cube(part, GeoTrackedBonePose.atPosition(new Vec3(x, y, z))));
    }

    private record Cube(GeoEntityPart<?> part, GeoTrackedBonePose pose) implements GeoMultipartPartState {
        @Override
        public GeoTrackedBonePose previousPose() {
            return this.pose;
        }

        @Override
        public AABB enclosingBox() {
            return this.pose.computeEnclosingBox(1.0, 1.0, 1.0);
        }
    }
}

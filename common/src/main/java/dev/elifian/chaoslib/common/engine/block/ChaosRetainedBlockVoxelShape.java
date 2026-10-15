package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedCollisionSettings;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartSweepResult;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;

import java.util.Optional;

public final class ChaosRetainedBlockVoxelShape extends ArrayVoxelShape {
    private static final double CONTACT_BACKOFF = 1.0E-7d;
    private final ChaosRetainedBlockCollision.Part part;
    private final AABB envelope;

    public ChaosRetainedBlockVoxelShape(ChaosRetainedBlockCollision.Part part) {
        super(
                fullCell(),
                new double[]{part.enclosingBox().minX, part.enclosingBox().maxX},
                new double[]{part.enclosingBox().minY, part.enclosingBox().maxY},
                new double[]{part.enclosingBox().minZ, part.enclosingBox().maxZ});
        this.part = part;
        this.envelope = part.enclosingBox();
    }

    public ChaosRetainedBlockCollision.Part part() {
        return this.part;
    }

    @Override
    public double collide(Direction.Axis axis, AABB collisionBox, double desiredOffset) {
        if (Math.abs(desiredOffset) < 1.0E-7d || !overlapsOnOtherAxes(axis, collisionBox, desiredOffset)) {
            return desiredOffset;
        }
        Vec3 center = collisionBox.getCenter();
        Vec3 half = new Vec3(
                (collisionBox.maxX - collisionBox.minX) * 0.5d,
                (collisionBox.maxY - collisionBox.minY) * 0.5d,
                (collisionBox.maxZ - collisionBox.minZ) * 0.5d);
        Vec3 movement = switch (axis) {
            case X -> new Vec3(desiredOffset, 0.0d, 0.0d);
            case Y -> new Vec3(0.0d, desiredOffset, 0.0d);
            case Z -> new Vec3(0.0d, 0.0d, desiredOffset);
        };
        Optional<GeoMultipartSweepResult> hit = GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(
                this.part.pose(), this.part.width(), this.part.height(), this.part.depth(),
                center, half.x, half.y, half.z, movement);
        if (hit.isEmpty()) {
            return desiredOffset;
        }
        if (hit.get().time() <= 0.0d) {
            Double stuckOffset = this.escapeOffsetIfStuck(axis, center, half, desiredOffset);
            if (stuckOffset != null) {
                return stuckOffset;
            }
        }
        double contactTime = Math.max(
                0.0d, hit.get().time() - CONTACT_BACKOFF / Math.max(Math.abs(desiredOffset), 1.0E-9d));
        return desiredOffset * contactTime;
    }

    private boolean overlapsOnOtherAxes(Direction.Axis axis, AABB collisionBox, double desiredOffset) {
        AABB sweptBox = switch (axis) {
            case X -> collisionBox.expandTowards(desiredOffset, 0.0d, 0.0d);
            case Y -> collisionBox.expandTowards(0.0d, desiredOffset, 0.0d);
            case Z -> collisionBox.expandTowards(0.0d, 0.0d, desiredOffset);
        };
        return sweptBox.intersects(this.envelope);
    }

    private Double escapeOffsetIfStuck(Direction.Axis axis, Vec3 center, Vec3 halfExtents, double desiredOffset) {
        Vec3 penetration = GeoMultipartHitboxMath.penetrationVector(
                this.part.pose(), this.part.width(), this.part.height(), this.part.depth(),
                center, halfExtents.x, halfExtents.y, halfExtents.z);
        if (penetration.lengthSqr() <= ChaosRetainedCollisionSettings.get()
                .contactSkin() * ChaosRetainedCollisionSettings.get().contactSkin()) {
            return null;
        }
        double penetrationOnAxis = switch (axis) {
            case X -> penetration.x;
            case Y -> penetration.y;
            case Z -> penetration.z;
        };
        if (penetrationOnAxis == 0.0d || Math.signum(penetrationOnAxis) == Math.signum(desiredOffset)) {
            return desiredOffset;
        }
        double correction = penetrationOnAxis * ChaosRetainedCollisionSettings.get().depenetrationRate();
        if (Math.abs(correction) > ChaosRetainedCollisionSettings.get().maxDepenetrationStep()) {
            correction = Math.copySign(ChaosRetainedCollisionSettings.get().maxDepenetrationStep(), correction);
        }
        return correction;
    }

    private static BitSetDiscreteVoxelShape fullCell() {
        BitSetDiscreteVoxelShape cell = new BitSetDiscreteVoxelShape(1, 1, 1);
        cell.fill(0, 0, 0);
        return cell;
    }
}

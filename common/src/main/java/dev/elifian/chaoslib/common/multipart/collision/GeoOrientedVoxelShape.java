package dev.elifian.chaoslib.common.multipart.collision;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartSweepResult;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;

import java.util.Optional;
//#if MC >= 26.3
//$$ import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
//$$ import it.unimi.dsi.fastutil.doubles.DoubleList;
//$$ import net.minecraft.world.phys.shapes.VoxelShape;
//#endif

//#if MC >= 26.3
//$$ public final class GeoOrientedVoxelShape extends VoxelShape {
//#else
public final class GeoOrientedVoxelShape extends ArrayVoxelShape {
//#endif
    private static final double CONTACT_BACKOFF = 1.0E-7d;
    private static final double CONTACT_SKIN = 2.0E-3d;

    private final GeoMultipartPartState state;
    private final AABB envelope;

    public GeoOrientedVoxelShape(GeoMultipartPartState state) {
        this(state, state.enclosingBox());
    }

    public GeoMultipartPartState state() {
        return this.state;
    }

    @Override
    public double collide(Direction.Axis axis, AABB collisionBox, double desiredOffset) {
        if (Math.abs(desiredOffset) < 1.0E-7d || !overlapsOnOtherAxes(axis, collisionBox, desiredOffset)) {
            return desiredOffset;
        }

        Vec3 halfExtents = GeoMultipartCollisionSolver.halfExtentsOf(collisionBox);
        Vec3 center = collisionBox.getCenter();
        Vec3 movement = switch (axis) {
            case X -> new Vec3(desiredOffset, 0.0d, 0.0d);
            case Y -> new Vec3(0.0d, desiredOffset, 0.0d);
            case Z -> new Vec3(0.0d, 0.0d, desiredOffset);
        };

        Optional<GeoMultipartSweepResult> hit = this.state.part().sweepAgainst(this.state.pose(), center, halfExtents.x, halfExtents.y, halfExtents.z, movement);
        if (hit.isEmpty()) return desiredOffset;

        if (hit.get().time() <= 0.0d) {
            Double stuckOffset = this.escapeOffsetIfStuck(axis, center, halfExtents, desiredOffset);
            if (stuckOffset != null) return stuckOffset;
        }

        double contactTime = Math.max(0.0d, hit.get().time() - CONTACT_BACKOFF / Math.max(Math.abs(desiredOffset), 1.0E-9d));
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
        Vec3 penetration = this.state.part().computePenetration(this.state.pose(), center, halfExtents.x, halfExtents.y, halfExtents.z);
        if (penetration.lengthSqr() <= CONTACT_SKIN * CONTACT_SKIN) return null;

        double penetrationOnAxis = switch (axis) {
            case X -> penetration.x;
            case Y -> penetration.y;
            case Z -> penetration.z;
        };
        if (penetrationOnAxis == 0.0d || Math.signum(penetrationOnAxis) == Math.signum(desiredOffset)) {
            return desiredOffset;
        }
        return 0.0d;
    }

    private static BitSetDiscreteVoxelShape fullCell() {
        BitSetDiscreteVoxelShape cell = new BitSetDiscreteVoxelShape(1, 1, 1);
        cell.fill(0, 0, 0);
        return cell;
    }

//#if MC >= 26.3
    //$$ private final DoubleList xs;
    //$$ private final DoubleList ys;
    //$$ private final DoubleList zs;
//$$
    //$$ @Override
    //$$ public DoubleList getCoords(Direction.Axis axis) {
        //$$ return switch (axis) {
            //$$ case X -> this.xs;
            //$$ case Y -> this.ys;
            //$$ case Z -> this.zs;
        //$$ };
    //$$ }
//$$
    //$$ private GeoOrientedVoxelShape(GeoMultipartPartState state, AABB envelope) {
        //$$ super(fullCell());
        //$$ this.xs = DoubleArrayList.wrap(new double[]{envelope.minX, envelope.maxX});
        //$$ this.ys = DoubleArrayList.wrap(new double[]{envelope.minY, envelope.maxY});
        //$$ this.zs = DoubleArrayList.wrap(new double[]{envelope.minZ, envelope.maxZ});
        //$$ this.state = state;
        //$$ this.envelope = envelope;
    //$$ }
//#else
    private GeoOrientedVoxelShape(GeoMultipartPartState state, AABB envelope) {
        super(fullCell(), new double[]{envelope.minX, envelope.maxX}, new double[]{envelope.minY, envelope.maxY}, new double[]{envelope.minZ, envelope.maxZ});
        this.state = state;
        this.envelope = envelope;
    }
//#endif

}

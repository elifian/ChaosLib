package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedCollisionSettings;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartSweepResult;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
//#if MC >= 26.3
//$$ import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
//$$ import it.unimi.dsi.fastutil.doubles.DoubleList;
//$$ import net.minecraft.world.phys.shapes.VoxelShape;
//#endif

//#if MC >= 26.3
//$$ public final class ChaosRetainedBlockVoxelShape extends VoxelShape {
//#else
public final class ChaosRetainedBlockVoxelShape extends ArrayVoxelShape {
//#endif
    private static final double CONTACT_BACKOFF = 1.0E-7d;
    private final ChaosRetainedBlockCollision.Part part;
    private final AABB envelope;

    public ChaosRetainedBlockCollision.Part part() {
        return this.part;
    }

    @Override
    public double collide(Direction.Axis axis, AABB collisionBox, double desiredOffset) {
        if (Math.abs(desiredOffset) < 1.0E-7d || !overlapsOnOtherAxes(axis, collisionBox, desiredOffset)) {
            return desiredOffset;
        }
        Vec3 center = collisionBox.getCenter();
        Vec3 half = new Vec3((collisionBox.maxX - collisionBox.minX) * 0.5d, (collisionBox.maxY - collisionBox.minY) * 0.5d, (collisionBox.maxZ - collisionBox.minZ) * 0.5d);
        Vec3 movement = switch (axis) {
            case X -> new Vec3(desiredOffset, 0.0d, 0.0d);
            case Y -> new Vec3(0.0d, desiredOffset, 0.0d);
            case Z -> new Vec3(0.0d, 0.0d, desiredOffset);
        };
        Optional<GeoMultipartSweepResult> hit = GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(this.part.pose(), this.part.width(), this.part.height(), this.part.depth(), center, half.x, half.y, half.z, movement);
        if (hit.isEmpty()) return desiredOffset;
        if (hit.get().time() <= 0.0d) {
            Double stuckOffset = this.escapeOffsetIfStuck(axis, center, half, desiredOffset);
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
        Vec3 penetration = GeoMultipartHitboxMath.penetrationVector(this.part.pose(), this.part.width(), this.part.height(), this.part.depth(), center, halfExtents.x, halfExtents.y, halfExtents.z);
        double contactSkin = ChaosRetainedCollisionSettings.get().contactSkin();
        if (penetration.lengthSqr() <= contactSkin * contactSkin) return null;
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
    //$$ public ChaosRetainedBlockVoxelShape(ChaosRetainedBlockCollision.Part part) {
        //$$ super(fullCell());
        //$$ AABB box = part.enclosingBox();
        //$$ this.xs = DoubleArrayList.wrap(new double[]{box.minX, box.maxX});
        //$$ this.ys = DoubleArrayList.wrap(new double[]{box.minY, box.maxY});
        //$$ this.zs = DoubleArrayList.wrap(new double[]{box.minZ, box.maxZ});
        //$$ this.part = part;
        //$$ this.envelope = part.enclosingBox();
    //$$ }
//#else
    public ChaosRetainedBlockVoxelShape(ChaosRetainedBlockCollision.Part part) {
        super(fullCell(), new double[]{part.enclosingBox().minX, part.enclosingBox().maxX}, new double[]{part.enclosingBox().minY, part.enclosingBox().maxY}, new double[]{part.enclosingBox().minZ, part.enclosingBox().maxZ});
        this.part = part;
        this.envelope = part.enclosingBox();
    }
//#endif

}

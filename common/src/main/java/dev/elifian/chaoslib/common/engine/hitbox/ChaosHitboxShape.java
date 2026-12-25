package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedCollisionSettings;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartSweepResult;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import org.jetbrains.annotations.Nullable;
//#if MC >= 26.3
//$$ import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
//$$ import it.unimi.dsi.fastutil.doubles.DoubleList;
//$$ import net.minecraft.world.phys.shapes.VoxelShape;
//#endif

/**
 * Shape of oriented {@link ChaosHitbox} parts. Its voxel bounds are the enclosing box, so broad-phase checks stay
 * vanilla; {@link #collide} sweeps and {@link #clip} rays against the turned boxes themselves. Parts are in world
 * coordinates, so collide works on the unmoved shape the hitbox collision path adds, and clip on the block shape
 * vanilla hands to {@code BlockGetter.clip} without moving it.
 */
//#if MC >= 26.3
//$$ public final class ChaosHitboxShape extends VoxelShape {
//#else
public final class ChaosHitboxShape extends ArrayVoxelShape {
//#endif
    private static final double CONTACT_BACKOFF = 1.0E-7d;
    private final List<ChaosHitbox> parts;

    public List<ChaosHitbox> parts() {
        return this.parts;
    }

    @Override
    public @Nullable BlockHitResult clip(Vec3 from, Vec3 to, BlockPos pos) {
        Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(this.parts, null, from, to, 0.0d);
        if (hit.isEmpty()) return null;
        Vec3 location = hit.get().location();
        return new BlockHitResult(location, ChaosHitboxRays.face(hit.get().part(), location), pos, false);
    }

    @Override
    public double collide(Direction.Axis axis, AABB collisionBox, double desiredOffset) {
        double offset = desiredOffset;
        for (ChaosHitbox part : this.parts) offset = collide(part, axis, collisionBox, offset);
        return offset;
    }

    private double collide(ChaosHitbox part, Direction.Axis axis, AABB collisionBox, double desiredOffset) {
        if (Math.abs(desiredOffset) < 1.0E-7d || !overlapsOnOtherAxes(part.enclosingBox(), axis, collisionBox, desiredOffset)) {
            return desiredOffset;
        }
        Vec3 center = collisionBox.getCenter();
        Vec3 half = new Vec3((collisionBox.maxX - collisionBox.minX) * 0.5d, (collisionBox.maxY - collisionBox.minY) * 0.5d, (collisionBox.maxZ - collisionBox.minZ) * 0.5d);
        Vec3 movement = switch (axis) {
            case X -> new Vec3(desiredOffset, 0.0d, 0.0d);
            case Y -> new Vec3(0.0d, desiredOffset, 0.0d);
            case Z -> new Vec3(0.0d, 0.0d, desiredOffset);
        };
        Optional<GeoMultipartSweepResult> hit = GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(part.pose(), part.width(), part.height(), part.depth(), center, half.x, half.y, half.z, movement);
        if (hit.isEmpty()) return desiredOffset;
        if (hit.get().time() <= 0.0d) {
            Double stuckOffset = escapeOffsetIfStuck(part, axis, center, half, desiredOffset);
            if (stuckOffset != null) return stuckOffset;
        }
        double contactTime = Math.max(0.0d, hit.get().time() - CONTACT_BACKOFF / Math.max(Math.abs(desiredOffset), 1.0E-9d));
        return desiredOffset * contactTime;
    }

    private static boolean overlapsOnOtherAxes(AABB envelope, Direction.Axis axis, AABB collisionBox, double desiredOffset) {
        AABB sweptBox = switch (axis) {
            case X -> collisionBox.expandTowards(desiredOffset, 0.0d, 0.0d);
            case Y -> collisionBox.expandTowards(0.0d, desiredOffset, 0.0d);
            case Z -> collisionBox.expandTowards(0.0d, 0.0d, desiredOffset);
        };
        return sweptBox.intersects(envelope);
    }

    private static @Nullable Double escapeOffsetIfStuck(ChaosHitbox part, Direction.Axis axis, Vec3 center, Vec3 halfExtents, double desiredOffset) {
        Vec3 penetration = GeoMultipartHitboxMath.penetrationVector(part.pose(), part.width(), part.height(), part.depth(), center, halfExtents.x, halfExtents.y, halfExtents.z);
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
    //$$ public ChaosHitboxShape(List<ChaosHitbox> parts, AABB bounds) {
        //$$ super(fullCell());
        //$$ AABB box = bounds;
        //$$ this.xs = DoubleArrayList.wrap(new double[]{box.minX, box.maxX});
        //$$ this.ys = DoubleArrayList.wrap(new double[]{box.minY, box.maxY});
        //$$ this.zs = DoubleArrayList.wrap(new double[]{box.minZ, box.maxZ});
        //$$ this.parts = parts;
    //$$ }
//#else
    /** bounds is the voxel box: the parts' enclosing box, moved into the cell for block shapes. */
    public ChaosHitboxShape(List<ChaosHitbox> parts, AABB bounds) {
        super(fullCell(), new double[]{bounds.minX, bounds.maxX}, new double[]{bounds.minY, bounds.maxY}, new double[]{bounds.minZ, bounds.maxZ});
        this.parts = parts;
    }
//#endif

}

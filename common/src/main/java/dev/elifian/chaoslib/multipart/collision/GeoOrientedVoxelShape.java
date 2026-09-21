package dev.elifian.chaoslib.multipart.collision;

import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.api.multipart.GeoMultipartSweepResult;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;

import java.util.Optional;

/**
 * A collision shape backed by an oriented multipart hitbox.
 * <p>
 * Vanilla shapes are axis-aligned and cannot express a rotated box, but the movement solver never needs
 * the shape itself - it only asks each shape how far a box may travel along one axis
 * ({@code VoxelShape#collide}). Overriding that one method keeps the exact oriented box while handing
 * everything else to vanilla: axis order, step-up probes, sneak-edge protection, auto-jump, {@code
 * onGround}. That is what stops movement on and around parts from needing hand-written corrections.
 * <p>
 * Everything else about the shape - its bounds, its boxes - is the axis-aligned envelope, which is all
 * the surrounding vanilla code uses it for.
 */
public final class GeoOrientedVoxelShape extends ArrayVoxelShape {
    private static final double CONTACT_BACKOFF = 1.0E-7d;
    private static final double CONTACT_SKIN = 2.0E-3d;

    private final GeoMultipartPartState state;
    private final AABB envelope;

    public GeoOrientedVoxelShape(GeoMultipartPartState state) {
        this(state, state.enclosingBox());
    }

    private GeoOrientedVoxelShape(GeoMultipartPartState state, AABB envelope) {
        super(
                fullCell(),
                new double[]{envelope.minX, envelope.maxX},
                new double[]{envelope.minY, envelope.maxY},
                new double[]{envelope.minZ, envelope.maxZ}
        );
        this.state = state;
        this.envelope = envelope;
    }

    /**
     * Returns the hitbox this shape stands for.
     */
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

        Optional<GeoMultipartSweepResult> hit = this.state.part().sweepAgainst(
                this.state.pose(),
                center,
                halfExtents.x,
                halfExtents.y,
                halfExtents.z,
                movement
        );
        if (hit.isEmpty()) {
            return desiredOffset;
        }

        if (hit.get().time() <= 0.0d) {
            Double stuckOffset = this.escapeOffsetIfStuck(axis, center, halfExtents, desiredOffset);
            if (stuckOffset != null) {
                return stuckOffset;
            }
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

    /**
     * Returns the offset to use if the box is already embedded past the anti-stuck skin, or {@code
     * null} if it is not embedded and the caller should fall through to the normal sweep result.
     * <p>
     * A part that walks into a standing entity can embed it well past the skin in a single tick.
     * Disabling collision outright once that happens - the previous behaviour - let the entity then
     * be pushed, or walk, clean through solid geometry for as long as the part kept advancing through
     * it. Only the direction that reduces the overlap (leaving the hitbox) is left unclipped here;
     * continuing further into the hitbox is blocked exactly like any other solid contact.
     */
    private Double escapeOffsetIfStuck(Direction.Axis axis, Vec3 center, Vec3 halfExtents, double desiredOffset) {
        Vec3 penetration = this.state.part().computePenetration(
                this.state.pose(),
                center,
                halfExtents.x,
                halfExtents.y,
                halfExtents.z
        );
        if (penetration.lengthSqr() <= CONTACT_SKIN * CONTACT_SKIN) {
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
        return 0.0d;
    }

    private static BitSetDiscreteVoxelShape fullCell() {
        BitSetDiscreteVoxelShape cell = new BitSetDiscreteVoxelShape(1, 1, 1);
        cell.fill(0, 0, 0);
        return cell;
    }
}

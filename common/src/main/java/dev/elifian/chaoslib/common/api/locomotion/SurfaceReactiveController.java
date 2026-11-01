package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Reactive steering with no pathfinding: it heads straight along whatever surface it clings to toward a target the
 * mod sets each tick, climbing whatever is in the way, and wanders when there is none. Choosing the target (chasing,
 * fleeing, patrolling) is the mod's AI; this only turns an intent into surface locomotion. Use
 * {@link SurfacePathController} when the walker must route around obstacles instead of pushing straight at them.
 *
 * The mob must also be a {@link GeoWalkerEntity}; its {@link GeoGait#maxSpeed()} caps the walk speed.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public final class SurfaceReactiveController implements GeoWalkerController {
    private final Mob mob;
    private double stopDistance = 2.5d;
    private boolean wandersWhenIdle = true;

    private @Nullable Vec3 target;
    private Vec3 wanderDirection = Vec3.ZERO;
    private int wanderTicks;

    public SurfaceReactiveController(Mob mob) {
        if (!(mob instanceof GeoWalkerEntity)) {
            throw new IllegalArgumentException("Surface reactive controller needs a GeoWalkerEntity mob");
        }
        this.mob = mob;
    }

    /** How close to the target counts as arrived; the walker then faces it but stops moving. */
    public SurfaceReactiveController withStopDistance(double stopDistance) {
        this.stopDistance = stopDistance;
        return this;
    }

    /** Whether to wander on its own when no target is set. */
    public SurfaceReactiveController withWandersWhenIdle(boolean wandersWhenIdle) {
        this.wandersWhenIdle = wandersWhenIdle;
        return this;
    }

    /** Set by the mod's AI: the world point to head to this tick, or null to go idle. */
    public void setTarget(@Nullable Vec3 target) {
        this.target = target;
    }

    @Override
    public void steer(GeoWalkerSteering steering) {
        Vec3 up = steering.up();
        Vec3 desired;
        boolean resting = false;
        if (this.target != null) {
            desired = this.target.subtract(steering.position());
            resting = desired.length() < this.stopDistance;
        } else if (this.wandersWhenIdle) {
            desired = this.wander(steering);
        } else {
            return;
        }
        Vec3 along = desired.subtract(up.scale(desired.dot(up)));
        if (along.lengthSqr() < 1.0e-4d) {
            Vec3 forward = steering.forward();
            along = forward.subtract(up.scale(forward.dot(up)));
            this.wanderDirection = along;
        }
        steering.face(along);
        if (!resting) steering.walk(along.normalize().scale(((GeoWalkerEntity) this.mob).getGait().maxSpeed()));
    }

    private Vec3 wander(GeoWalkerSteering steering) {
        if (--this.wanderTicks > 0) return this.wanderDirection;
        this.wanderTicks = 60 + this.mob.getRandom().nextInt(100);
        Vec3 up = steering.up();
        Vec3 forward = steering.forward();
        double turnAngle = (this.mob.getRandom().nextDouble() - 0.5d) * Math.PI * 1.5d;
        Vector3d turned = new Vector3d(forward.x, forward.y, forward.z).rotateAxis(turnAngle, up.x, up.y, up.z);
        this.wanderDirection = new Vec3(turned.x, turned.y, turned.z);
        return this.wanderDirection;
    }
}

package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Steers a ground walker along the path its vanilla {@link net.minecraft.world.level.pathfinder.PathNavigation}
 * already computes, so the entity keeps using ordinary goals, brain and target selection. The navigation plans the
 * route but never moves the entity: the walker owns its position, so only the waypoints are read here.
 *
 * The mob must also be a {@link GeoWalkerEntity}; its {@link GeoGait#maxSpeed()} caps the walk speed.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public final class GroundPathController implements GeoWalkerController {
    private final Mob mob;

    public GroundPathController(Mob mob) {
        if (!(mob instanceof GeoWalkerEntity)) {
            throw new IllegalArgumentException("Ground path controller needs a GeoWalkerEntity mob");
        }
        this.mob = mob;
    }

    @Override
    public void steer(GeoWalkerSteering steering) {
        Path path = this.mob.getNavigation().getPath();
        if (path == null || path.isDone()) return;

        Vec3 toward = path.getNextEntityPos(this.mob).subtract(steering.position());
        if (toward.lengthSqr() < 1.0e-6d) return;

        steering.face(toward);
        steering.walk(toward.normalize().scale(((GeoWalkerEntity) this.mob).getGait().maxSpeed()));
    }
}

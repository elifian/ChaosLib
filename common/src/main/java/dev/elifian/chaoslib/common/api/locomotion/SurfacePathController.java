package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Steers a surface walker along a {@link GeoSurfaceNavigation} route, advancing to the next waypoint once the body
 * reaches the current one and its back has turned to that waypoint's surface, so it tracks the path around corners
 * instead of cutting across them. Drive the navigation with {@link GeoSurfaceNavigation#moveTo} from the mob's AI.
 *
 * The mob must also be a {@link GeoWalkerEntity}; its {@link GeoGait#maxSpeed()} caps the walk speed.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public final class SurfacePathController implements GeoWalkerController {
    private static final double SURFACE_OFFSET = 0.45d;
    private static final int LOOKAHEAD = 2;

    private final Mob mob;
    private final GeoSurfaceNavigation navigation;
    private double arriveRadius = 0.6d;

    public SurfacePathController(Mob mob, GeoSurfaceNavigation navigation) {
        if (!(mob instanceof GeoWalkerEntity)) {
            throw new IllegalArgumentException("Surface path controller needs a GeoWalkerEntity mob");
        }
        this.mob = mob;
        this.navigation = navigation;
    }

    public GeoSurfaceNavigation navigation() {
        return this.navigation;
    }

    public SurfacePathController withArriveRadius(double arriveRadius) {
        this.arriveRadius = arriveRadius;
        return this;
    }

    @Override
    public void steer(GeoWalkerSteering steering) {
        GeoSurfacePath path = this.navigation.getPath();
        if (path == null || path.isDone()) return;

        Vec3 position = steering.position();
        while (!path.isDone() && position.distanceTo(path.current().center()) < this.arriveRadius) {
            path.advance();
        }
        if (path.isDone()) return;

        GeoSurfaceNode aimNode = path.lookahead(LOOKAHEAD);
        Vec3 aim = aimNode.center().subtract(aimNode.normalVector().scale(SURFACE_OFFSET));
        Vec3 toward = aim.subtract(position);
        if (toward.lengthSqr() < 1.0e-6d) return;

        steering.face(toward);
        steering.walk(toward.normalize().scale(((GeoWalkerEntity) this.mob).getGait().maxSpeed()));
    }
}

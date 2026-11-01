package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Entity carried by its legs: the server simulates the body and every foot, each foot stays where it landed and steps
 * when the body leaves it behind, and the body rests on the feet, so it climbs steps, walls and ceilings with grip.
 * The simulation moves the entity and owns the pelvis and leg bones; animations still drive every other bone.
 *
 * The legs must be listed in left/right pairs from front to back, left first. The server needs the model, so the
 * entity must also be a GeoMultipartEntity whose poses come from server animation.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public interface GeoWalkerEntity extends GeoFootPlantingEntity {
    GeoGait getGait();

    /** The controller steered each tick; return null to drive {@link #steer} by hand instead. */
    @Nullable
    default GeoWalkerController getWalkerController() {
        return null;
    }

    /** Called on the server every tick before the walker moves; forwards to {@link #getWalkerController()} by default. */
    default void steer(GeoWalkerSteering steering) {
        GeoWalkerController controller = this.getWalkerController();
        if (controller != null) controller.steer(steering);
    }

    /** Called on the server when a foot lands on the ground block. */
    default void onFootStep(Vec3 position, BlockState ground) {
    }
}

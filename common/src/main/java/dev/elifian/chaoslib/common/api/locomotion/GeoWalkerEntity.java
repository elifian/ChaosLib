package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Entity carried by its legs: the server simulates the body and every foot, each foot stays where it landed and steps
 * when the body leaves it behind, and the body rests on the feet, so it climbs steps, walls and ceilings with grip.
 * The simulation moves the entity and owns the pelvis and leg bones; animations still drive every other bone.
 * <p>
 * The legs must be listed in left/right pairs from front to back, left first. The server needs the model, so the
 * entity must also be a {@code GeoMultipartEntity} whose poses come from server animation.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public interface GeoWalkerEntity extends GeoFootPlantingEntity {
    GeoGait getGait();

    /** Called on the server every tick before the walker moves. */
    void steer(GeoWalkerSteering steering);

    /** Called on the server when a foot lands on {@code ground}. */
    default void onFootStep(Vec3 position, BlockState ground) {
    }
}

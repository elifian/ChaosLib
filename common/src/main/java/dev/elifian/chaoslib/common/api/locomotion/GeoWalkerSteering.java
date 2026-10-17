package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.phys.Vec3;

/** Current state of a walker and the commands it follows for one tick. Without commands the walker stands still. */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public interface GeoWalkerSteering {
    Vec3 position();

    /** Normal of the surface the walker stands on, as it prefers to orient its body. */
    Vec3 up();

    Vec3 forward();

    /** Whether any foot stands on the ground. */
    boolean isGrounded();

    /** Velocity to accelerate towards; only the part along the surface is used. */
    void walk(Vec3 velocity);

    /** Direction the body turns to face; it never rolls and pitches at most a little away from the surface. */
    void face(Vec3 direction);
}

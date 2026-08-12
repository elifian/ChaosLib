package dev.elifian.chaoslib.gpu.render;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.world.phys.Vec3;

/** Converts the level's interpolated sun angle into a normalized world direction. */
@ClientOnly
public final class ChaosSunDirection {
    private ChaosSunDirection() {
    }

    public static Vec3 fromSunAngle(float sunAngle) {
        return new Vec3(-Math.sin(sunAngle), Math.cos(sunAngle), 0.0d);
    }
}

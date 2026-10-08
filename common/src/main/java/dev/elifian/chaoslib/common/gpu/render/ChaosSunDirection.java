package dev.elifian.chaoslib.common.gpu.render;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.phys.Vec3;

@ClientOnly
public final class ChaosSunDirection {
    private ChaosSunDirection() {
    }

    public static Vec3 fromSunAngle(float sunAngle) {
        return new Vec3(-Math.sin(sunAngle), Math.cos(sunAngle), 0.0d);
    }
}

package dev.elifian.chaoslib.common.api.tick;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.tick.ChaosClientTicks;
import dev.elifian.chaoslib.common.tick.ChaosServerTicks;
import net.minecraft.world.level.Level;

/**
 * ChaosLib's own tick clock. The server counts its ticks and stops while paused or frozen; the client follows that
 * count with a smoothed estimate, so both sides read the same timeline regardless of world time changes.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosTicks {
    private ChaosTicks() {
    }

    public static long server() {
        return ChaosServerTicks.now();
    }

    /** Client estimate of the server tick, advanced smoothly between client ticks. */
    public static double client(float partialTick) {
        return ChaosClientTicks.now(partialTick);
    }

    public static long client() {
        return (long) Math.floor(ChaosClientTicks.now(0.0f));
    }

    /** The server count on a server level, the client estimate on a client level. */
    public static long of(Level level) {
        return level.isClientSide() ? client() : server();
    }
}

package dev.elifian.chaoslib.common.tick;

import java.util.function.ObjLongConsumer;
import net.minecraft.server.MinecraftServer;

public final class ChaosServerTicks {
    private static volatile long ticks;
    private static ObjLongConsumer<MinecraftServer> listener = (server, tick) -> {
    };

    private ChaosServerTicks() {
    }

    public static long now() {
        return ticks;
    }

    public static void onTick(ObjLongConsumer<MinecraftServer> listener) {
        ChaosServerTicks.listener = listener;
    }

    public static void tick(MinecraftServer server) {
        //#if MC >= 1.21.1
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        //#endif
        ticks++;
        listener.accept(server, ticks);
    }
}

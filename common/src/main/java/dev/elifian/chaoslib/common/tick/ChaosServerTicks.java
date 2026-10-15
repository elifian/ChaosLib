package dev.elifian.chaoslib.common.tick;

import dev.elifian.chaoslib.common.network.s2c.ChaosTickSyncS2CPacket;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ChaosServerTicks {
    private static final int SYNC_INTERVAL_TICKS = 2;

    private static volatile long ticks;

    private ChaosServerTicks() {
    }

    public static long now() {
        return ticks;
    }

    public static void tick(MinecraftServer server) {
        //#if MC >= 1.21.1
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        //#endif
        ticks++;
        if (ticks % SYNC_INTERVAL_TICKS == 0) {
            ChaosTickSyncS2CPacket packet = new ChaosTickSyncS2CPacket(ticks);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Services.NETWORK.sendToPlayer(player, packet);
            }
        }
    }
}

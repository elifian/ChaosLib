package dev.elifian.chaoslib.common.tick;

public final class ChaosClientTicks {
    private static final double RATE_SMOOTHING = 0.2d;
    private static final double OFFSET_SMOOTHING = 0.1d;
    private static final double MIN_RATE = 0.25d;
    private static final double MAX_RATE = 4.0d;
    private static final double MAX_LEAD_TICKS = 5.0d;
    private static final double MAX_LAG_TICKS = 3.0d;
    private static final double RESYNC_TICKS = 6.0d;

    private static boolean synced;
    private static double estimate;
    private static double rate = 1.0d;
    private static long latestServerTick;
    private static long clientTicks;
    private static long latestClientTicks;

    private ChaosClientTicks() {
    }

    public static void tick() {
        clientTicks++;
        if (synced) {
            estimate = clamp(estimate + rate);
        } else {
            estimate = clientTicks;
        }
    }

    public static void receive(long serverTick) {
        if (synced && serverTick <= latestServerTick && latestServerTick - serverTick <= RESYNC_TICKS) {
            return;
        }
        if (!synced || Math.abs(serverTick - estimate) > RESYNC_TICKS || clientTicks - latestClientTicks > RESYNC_TICKS) {
            synced = true;
            rate = 1.0d;
            estimate = serverTick;
        } else if (clientTicks > latestClientTicks) {
            double measured = (double) (serverTick - latestServerTick) / (clientTicks - latestClientTicks);
            rate += (Math.max(MIN_RATE, Math.min(MAX_RATE, measured)) - rate) * RATE_SMOOTHING;
            estimate += (serverTick - estimate) * OFFSET_SMOOTHING;
        }
        latestServerTick = serverTick;
        latestClientTicks = clientTicks;
        estimate = clamp(estimate);
    }

    public static double now(float partialTick) {
        return synced ? clamp(estimate + partialTick * rate) : estimate + partialTick;
    }

    public static long local() {
        return clientTicks;
    }

    private static double clamp(double tick) {
        return Math.max(latestServerTick - MAX_LAG_TICKS, Math.min(latestServerTick + MAX_LEAD_TICKS, tick));
    }
}

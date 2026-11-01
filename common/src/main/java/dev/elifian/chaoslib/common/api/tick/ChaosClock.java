package dev.elifian.chaoslib.common.api.tick;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Monotonic real-time clock for timers, budgets and animations; only differences between readings are meaningful. */
@ChaosApi.Since("2.2.0")
public final class ChaosClock {
    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final int CALIBRATION_READS = 10_000;
    private static final long READ_COST_NANOS = measureReadCost();

    private ChaosClock() {
    }

    public static long nanos() {
        return System.nanoTime();
    }

    public static long millis() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }

    /** Nanoseconds between two readings, minus the cost of one reading so short spans are not inflated; never negative. */
    public static long elapsed(long startNanos, long endNanos) {
        return Math.max(0L, endNanos - startNanos - READ_COST_NANOS);
    }

    private static long measureReadCost() {
        long cheapest = Long.MAX_VALUE;
        for (int i = 0; i < CALIBRATION_READS; i++) {
            long start = System.nanoTime();
            cheapest = Math.min(cheapest, System.nanoTime() - start);
        }
        return cheapest;
    }
}

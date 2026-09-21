package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.Minecraft;

/**
 * Runtime tunables for the retained ChaosEngine path.
 */
@ClientOnly
public final class ChaosEngineConfig {
    private static final float DEFAULT_MAX_RENDER_DISTANCE_BLOCKS = 256.0f;
    private static final int MAX_SECTION_REFRESHES_PER_FRAME = 8;
    private static final double CLOCK_WRAP_SECONDS = 1200.0d;
    private static final double MAX_FRAME_DELTA_SECONDS = 0.25d;
    private static boolean enabled = true;
    private static float maxRenderDistanceBlocks = DEFAULT_MAX_RENDER_DISTANCE_BLOCKS;
    private static long lastClockNanos = -1L;
    private static double animationClockSeconds;

    private ChaosEngineConfig() {
    }

    /** Returns whether the engine path may be used at all. */
    public static boolean isEnabled() {
        return enabled;
    }

    /** Enables or disables the engine path; disabling falls back to the per-object ChaosLib pipeline. */
    public static void setEnabled(boolean value) {
        enabled = value;
    }

    /** Returns the culling distance in blocks. */
    public static float getMaxRenderDistanceBlocks() {
        return maxRenderDistanceBlocks;
    }

    /** Sets the culling distance in blocks. */
    public static void setMaxRenderDistanceBlocks(float value) {
        maxRenderDistanceBlocks = Math.max(16.0f, value);
    }

    /** Returns how many dirty sections may be rescanned per frame, bounding registration cost. */
    public static int getMaxSectionRefreshesPerFrame() {
        return MAX_SECTION_REFRESHES_PER_FRAME;
    }

    /**
     * Returns the global animation clock in seconds.
     *
     * <p>Instances derive their pose bucket from this single uniform plus a per-instance phase, which is why
     * animation needs no per-object CPU update.
     *
     * <p>This is a client-owned wall clock, deliberately independent of {@link net.minecraft.world.level.Level
     * #getGameTime()}: that field is predicted locally once per client tick but hard-snapped to the server's
     * value by {@code ClientboundSetTimePacket} only once every 20 ticks (~1s). Any client/server tick-rate
     * mismatch in that window (render stalls, tick catch-up, network jitter) showed up as visible animations
     * (e.g. wing flaps) sawtoothing out of sync with the server-authoritative pose by up to that ~1s window
     * before each resync snapped them back. Driving the clock from {@link System#nanoTime()} instead removes
     * the periodic snap entirely; it still freezes while the game is paused, matching the previous behaviour.
     */
    public static float currentAnimationSeconds() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            lastClockNanos = -1L;
            return 0.0f;
        }

        long now = System.nanoTime();
        if (lastClockNanos >= 0L && !minecraft.isPaused()) {
            double deltaSeconds = (now - lastClockNanos) / 1.0e9d;
            animationClockSeconds += Math.min(Math.max(deltaSeconds, 0.0d), MAX_FRAME_DELTA_SECONDS);
            animationClockSeconds %= CLOCK_WRAP_SECONDS;
        }
        lastClockNanos = now;

        return (float) animationClockSeconds;
    }
}

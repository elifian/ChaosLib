package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;

@ClientOnly
public final class ChaosEngineConfig {
    private static final float RENDER_DISTANCE_MARGIN_BLOCKS = 32.0f;
    private static final float LOD1_DISTANCE_FRACTION = 0.4f;
    private static final float LOD2_DISTANCE_FRACTION = 0.6f;
    private static final float LOD3_DISTANCE_FRACTION = 0.85f;
    private static final int MAX_SECTION_REFRESHES_PER_FRAME = 8;
    private static final double CLOCK_WRAP_SECONDS = 1200.0d;
    private static final double MAX_FRAME_DELTA_SECONDS = 0.25d;
    private static boolean enabled = true;
    private static long lastClockNanos = -1L;
    private static double animationClockSeconds;

    private ChaosEngineConfig() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static float getMaxRenderDistanceBlocks() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0f + RENDER_DISTANCE_MARGIN_BLOCKS;
    }

    public static float getBlockRenderDistanceBlocks() {
        float chunkDistance = getMaxRenderDistanceBlocks();
        int configured = ChaosLibClientConfig.rendering().blockRenderDistance;
        if (configured >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED) {
            return Float.MAX_VALUE;
        }
        if (configured >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_CHUNKS) {
            return chunkDistance;
        }
        return Math.min(configured, chunkDistance);
    }

    public static boolean isLodEnabled() {
        return ChaosLibClientConfig.rendering().lod;
    }

    public static boolean isOcclusionCullingEnabled() {
        return ChaosLibClientConfig.rendering().occlusionCulling;
    }

    public static float getLodDistanceFraction(int level) {
        if (!isLodEnabled()) {
            return Float.POSITIVE_INFINITY;
        }
        return level == 1 ? LOD1_DISTANCE_FRACTION : level == 2 ? LOD2_DISTANCE_FRACTION : LOD3_DISTANCE_FRACTION;
    }


    public static int getMaxSectionRefreshesPerFrame() {
        return MAX_SECTION_REFRESHES_PER_FRAME;
    }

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

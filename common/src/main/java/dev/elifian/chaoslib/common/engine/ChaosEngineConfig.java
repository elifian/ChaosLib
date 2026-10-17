package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.util.RenderUtils;
import dev.elifian.chaoslib.common.tick.ChaosClientTicks;
import net.minecraft.client.Minecraft;

@ClientOnly
public final class ChaosEngineConfig {
    private static final float RENDER_DISTANCE_MARGIN_BLOCKS = 32.0f;
    private static final float LOD1_DISTANCE_FRACTION = 0.4f;
    private static final float LOD2_DISTANCE_FRACTION = 0.6f;
    private static final float LOD3_DISTANCE_FRACTION = 0.85f;
    private static final int MAX_SECTION_REFRESHES_PER_FRAME = 8;
    private static final double CLOCK_WRAP_SECONDS = 1200.0d;
    private static final double MAX_FRAME_DELTA_TICKS = 2.0d;
    private static boolean enabled = true;
    private static boolean hasFrame;
    private static double frameTicks;
    private static double frameClientTicks;
    private static double frameDeltaTicks;
    private static double frameDeltaClientTicks;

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

    public static double footPlantingDistanceSquared() {
        ChaosLibRenderingOptions rendering = ChaosLibClientConfig.rendering();
        double distance = rendering.footPlantingDistance;
        return rendering.footPlanting ? distance * distance : -1.0d;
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
            return 0.0f;
        }
        double seconds = ChaosTicks.client(RenderUtils.partialTick(minecraft)) / 20.0d;
        return (float) (seconds % CLOCK_WRAP_SECONDS);
    }

    public static void beginFrame() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            hasFrame = false;
            return;
        }
        float partialTick = RenderUtils.partialTick(minecraft);
        double ticks = ChaosTicks.client(partialTick);
        double clientTicks = ChaosClientTicks.local() + partialTick;
        boolean continuous = hasFrame && !minecraft.isPaused();
        frameDeltaTicks = continuous ? Math.max(0.0d, Math.min(MAX_FRAME_DELTA_TICKS, ticks - frameTicks)) : 0.0d;
        frameDeltaClientTicks = continuous ? Math.max(0.0d, Math.min(1.0d, clientTicks - frameClientTicks)) : 0.0d;
        frameTicks = ticks;
        frameClientTicks = clientTicks;
        hasFrame = true;
    }

    public static float previousAnimationSeconds() {
        return currentAnimationSeconds() - (float) (frameDeltaTicks / 20.0d);
    }

    public static float previousPartialTick(float partialTick) {
        return partialTick - (float) frameDeltaClientTicks;
    }
}

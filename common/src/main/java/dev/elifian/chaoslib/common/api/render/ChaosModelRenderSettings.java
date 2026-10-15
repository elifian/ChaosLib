package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-model tuning of the retained renderer. Values are read when a model is first registered for drawing,
 * so set them during client initialisation.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosModelRenderSettings {
    /** Pose samples baked per animation clip when a model has no explicit value. */
    public static final int DEFAULT_POSE_BUCKETS = 64;

    private static final Map<ResourceLocation, Integer> POSE_BUCKETS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, float[]> LOD_FRACTIONS = new ConcurrentHashMap<>();

    private ChaosModelRenderSettings() {
    }

    /**
     * Sets how many poses of the model's animation clip are baked; more buckets give smoother motion at
     * the cost of GPU memory. Clamped to 1..1024.
     */
    public static void setPoseBuckets(ResourceLocation model, int buckets) {
        POSE_BUCKETS.put(model, Math.max(1, Math.min(1024, buckets)));
    }

    public static int poseBuckets(ResourceLocation model) {
        return POSE_BUCKETS.getOrDefault(model, DEFAULT_POSE_BUCKETS);
    }

    /**
     * Sets the distances at which the model switches to coarser detail levels, as fractions of the retained
     * render distance: level 1 (merged small cubes), level 2 (coarser), level 3 (one box per bone). Values
     * are clamped to 0..1 and forced to be non-decreasing. Ignored while LOD is disabled in client options.
     */
    public static void setLodDistances(ResourceLocation model, float level1, float level2, float level3) {
        float first = Math.max(0.0f, Math.min(1.0f, level1));
        float second = Math.max(first, Math.min(1.0f, level2));
        float third = Math.max(second, Math.min(1.0f, level3));
        LOD_FRACTIONS.put(model, new float[]{first, second, third});
    }

    /** LOD fractions from {@link #setLodDistances}, null for the defaults. */
    public static float @Nullable [] lodDistances(ResourceLocation model) {
        float[] fractions = LOD_FRACTIONS.get(model);
        return fractions == null ? null : fractions.clone();
    }
}

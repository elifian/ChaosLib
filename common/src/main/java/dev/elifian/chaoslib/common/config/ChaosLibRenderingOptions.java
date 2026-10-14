package dev.elifian.chaoslib.common.config;


import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosLibRenderingOptions {
    public static final int BLOCK_RENDER_DISTANCE_STEP = 16;
    public static final int BLOCK_RENDER_DISTANCE_MAX = 512;
    public static final int BLOCK_RENDER_DISTANCE_CHUNKS = BLOCK_RENDER_DISTANCE_MAX + BLOCK_RENDER_DISTANCE_STEP;
    public static final int DEFAULT_BLOCK_RENDER_DISTANCE = 64;
    public static final ChaosGraphicsApi DEFAULT_GRAPHICS_API = ChaosGraphicsApi.VULKAN;
    public static final int BLOCK_RENDER_DISTANCE_UNLIMITED = BLOCK_RENDER_DISTANCE_CHUNKS + BLOCK_RENDER_DISTANCE_STEP;

    @ChaosConfigComment("Safer rendering path for AMD/ATI GPUs: auto, force_default or force_amd_safe.")
    public ChaosAmdRenderingSafetyMode amdRenderingSafetyMode = ChaosAmdRenderingSafetyMode.AUTO;
    @ChaosConfigComment("API for ChaosLib compute work: opengl or vulkan. Vulkan shares memory with OpenGL and falls " +
            "back to it. Switches without a restart.")
    public ChaosGraphicsApi graphicsApi = DEFAULT_GRAPHICS_API;
    @ChaosConfigComment("Simplify distant models: small parts disappear first.")
    public boolean lod = true;
    @ChaosConfigComment("Skip models hidden behind terrain using a depth pyramid of the current frame.")
    public boolean occlusionCulling = true;
    @ChaosConfigComment("Distance in blocks at which retained blocks stop being drawn, 16..512 in steps of 16. 528 = " +
            "chunk render distance, 544 = unlimited.")
    public int blockRenderDistance = DEFAULT_BLOCK_RENDER_DISTANCE;
    @ChaosConfigComment("Radius of the light volume around the camera in chunk sections, 2..16.")
    public int lightVolumeRadiusSections = 6;
    @ChaosConfigComment("Time per frame for light volume updates in microseconds, 250..20000.")
    public int lightVolumeUpdateBudgetMicros = 2000;
    @ChaosConfigComment("Time per frame for colored light updates in microseconds, 250..20000.")
    public int coloredLightBudgetMicros = 1500;

    public ChaosLibRenderingOptions copy() {
        ChaosLibRenderingOptions copy = new ChaosLibRenderingOptions();
        copy.amdRenderingSafetyMode = this.amdRenderingSafetyMode;
        copy.graphicsApi = this.graphicsApi;
        copy.lod = this.lod;
        copy.occlusionCulling = this.occlusionCulling;
        copy.blockRenderDistance = this.blockRenderDistance;
        copy.lightVolumeRadiusSections = this.lightVolumeRadiusSections;
        copy.lightVolumeUpdateBudgetMicros = this.lightVolumeUpdateBudgetMicros;
        copy.coloredLightBudgetMicros = this.coloredLightBudgetMicros;
        return copy;
    }
}

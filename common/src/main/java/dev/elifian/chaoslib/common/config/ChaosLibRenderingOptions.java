package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosConfigComment;
import java.util.ArrayList;
import java.util.List;

@ClientOnly
public final class ChaosLibRenderingOptions {
    public static final int BLOCK_RENDER_DISTANCE_STEP = 16;
    public static final int BLOCK_RENDER_DISTANCE_MAX = 512;
    public static final int BLOCK_RENDER_DISTANCE_CHUNKS = BLOCK_RENDER_DISTANCE_MAX + BLOCK_RENDER_DISTANCE_STEP;
    public static final int DEFAULT_BLOCK_RENDER_DISTANCE = 64;
    public static final int BLOCK_RENDER_DISTANCE_UNLIMITED = BLOCK_RENDER_DISTANCE_CHUNKS + BLOCK_RENDER_DISTANCE_STEP;

    @ChaosConfigComment("Safer rendering path for AMD/ATI GPUs: auto, force_default or force_amd_safe.")
    public ChaosAmdRenderingSafetyMode amdRenderingSafetyMode = ChaosAmdRenderingSafetyMode.AUTO;
    @ChaosConfigComment("Simplify distant models: small parts disappear first.")
    public boolean lod = true;
    @ChaosConfigComment("Skip models hidden behind terrain using a depth pyramid of the current frame.")
    public boolean occlusionCulling = true;
    @ChaosConfigComment("Distance in blocks at which retained blocks stop being drawn, 16..512 in steps of 16. 528 = chunk render distance, 544 = unlimited.")
    public int blockRenderDistance = DEFAULT_BLOCK_RENDER_DISTANCE;
    @ChaosConfigComment("Radius of the light volume around the camera in chunk sections, 2..16.")
    public int lightVolumeRadiusSections = 6;
    @ChaosConfigComment("Time per frame for light volume updates in microseconds, 250..20000.")
    public int lightVolumeUpdateBudgetMicros = 2000;
    @ChaosConfigComment("Time per frame for colored light updates in microseconds, 250..20000.")
    public int coloredLightBudgetMicros = 600;
    @ChaosConfigComment("Skip tracking moved blocks on ships for colored light while no colored light source exists.")
    public boolean coloredLightSkipUnlitBlockers = true;
    @ChaosConfigComment("Bend the legs of foot planting entities onto uneven ground.")
    public boolean footPlanting = true;
    @ChaosConfigComment("Distance in blocks within which legs are planted on the ground, 8..128.")
    public int footPlantingDistance = 48;
    @ChaosConfigComment("Record items drawn by block entity and item entity renderers once and replay the recorded vertices instead of rebuilding every quad each frame.")
    public boolean itemReplay = true;
    @ChaosConfigComment("Draw chests and other block entities that have a ChaosLib visual on the GPU instead of their vanilla renderer. A type another mod renders or models differently keeps its own renderer.")
    public boolean blockEntityVisuals = true;
    @ChaosConfigComment("Block entity types left to their own renderer even with blockEntityVisuals on, as type ids like \"minecraft:bell\". Ids of mods that are not installed are kept.")
    public List<String> disabledBlockEntityVisuals = new ArrayList<>();

    public ChaosLibRenderingOptions copy() {
        ChaosLibRenderingOptions copy = new ChaosLibRenderingOptions();
        copy.amdRenderingSafetyMode = this.amdRenderingSafetyMode;
        copy.lod = this.lod;
        copy.occlusionCulling = this.occlusionCulling;
        copy.blockRenderDistance = this.blockRenderDistance;
        copy.lightVolumeRadiusSections = this.lightVolumeRadiusSections;
        copy.lightVolumeUpdateBudgetMicros = this.lightVolumeUpdateBudgetMicros;
        copy.coloredLightBudgetMicros = this.coloredLightBudgetMicros;
        copy.coloredLightSkipUnlitBlockers = this.coloredLightSkipUnlitBlockers;
        copy.footPlanting = this.footPlanting;
        copy.footPlantingDistance = this.footPlantingDistance;
        copy.itemReplay = this.itemReplay;
        copy.blockEntityVisuals = this.blockEntityVisuals;
        copy.disabledBlockEntityVisuals = new ArrayList<>(this.disabledBlockEntityVisuals);
        return copy;
    }
}

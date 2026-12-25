package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.common.client.screen.ChaosBlockVisualsScreen;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumBlockEntityOptionRegistry;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuDriverInfo;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosSetting;
import dev.elifian.chaoslib.core.config.ChaosSettingImpact;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;

/** The ChaosLib client settings, declared once for the Sodium pages and the ChaosLib settings screen. */
@ClientOnly
public final class ChaosLibSettings {
    private static final String OPTION_KEY = "chaoslib.sodium.option.";
    private static final String AMD_SAFETY_KEY = "chaoslib.config.option.amd_rendering_safety_mode";

    private ChaosLibSettings() {
    }

    public static ChaosSetting.Page<ChaosLibClientOptions> generalPage() {
        List<ChaosSetting<ChaosLibClientOptions>> settings = List.of(
                toggle("sodium/debug_overlay", "debug_overlay", ChaosSettingImpact.LOW, false, options -> options.sodium.showDebugOverlay, (options, value) -> options.sodium.showDebugOverlay = value),
                toggle("sodium/block_zones", "block_zones", ChaosSettingImpact.LOW, true, options -> options.sodium.showBlockZones, (options, value) -> options.sodium.showBlockZones = value),
                toggle("rendering/lod", "lod", ChaosSettingImpact.MEDIUM, true, options -> options.rendering.lod, (options, value) -> options.rendering.lod = value),
                toggle("rendering/occlusion_culling", "occlusion_culling", ChaosSettingImpact.HIGH, true, options -> options.rendering.occlusionCulling, (options, value) -> options.rendering.occlusionCulling = value),
                toggle("rendering/item_replay", "item_replay", ChaosSettingImpact.MEDIUM, true, options -> options.rendering.itemReplay, (options, value) -> options.rendering.itemReplay = value),
                toggle("rendering/block_entity_visuals", "block_entity_visuals", ChaosSettingImpact.HIGH, true, options -> options.rendering.blockEntityVisuals, (options, value) -> options.rendering.blockEntityVisuals = value),
                new ChaosSetting.Link<>("rendering/block_entity_visuals_menu", optionName("block_entity_visuals_menu"), optionTooltip("block_entity_visuals_menu"), ChaosBlockVisualsScreen::new),
                new ChaosSetting.Whole<>("rendering/block_render_distance", optionName("block_render_distance"), optionTooltip("block_render_distance"), ChaosSettingImpact.HIGH, ChaosLibRenderingOptions.DEFAULT_BLOCK_RENDER_DISTANCE, ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP, ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED, ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP, ChaosLibSettings::formatBlockDistance, options -> options.rendering.blockRenderDistance, (options, value) -> options.rendering.blockRenderDistance = value),
                new ChaosSetting.Choice<>("rendering/amd_rendering_safety_mode", Component.translatable(AMD_SAFETY_KEY), Component.translatable(AMD_SAFETY_KEY + ".tooltip"), ChaosSettingImpact.HIGH, ChaosAmdRenderingSafetyMode.class, ChaosAmdRenderingSafetyMode.AUTO, ChaosAmdRenderingSafetyMode::displayText, ChaosGpuDriverInfo.isAmdAtiRadeon(), true, options -> options.rendering.amdRenderingSafetyMode, (options, value) -> options.rendering.amdRenderingSafetyMode = value));
        return new ChaosSetting.Page<>("block_entity_rendering", Component.translatable("chaoslib.sodium.page.block_entity_rendering"), List.of(new ChaosSetting.Group<>("sodium/global", null, settings)));
    }

    /** One group per registered block entity model; an empty page when no mod registered any. */
    public static ChaosSetting.Page<ChaosLibClientOptions> individualPage() {
        List<ChaosSetting.Group<ChaosLibClientOptions>> groups = new ArrayList<>();
        for (ChaosSodiumBlockEntityOptionRegistry.Entry entry : ChaosSodiumBlockEntityOptionRegistry.entries()) groups.add(objectGroup(entry));
        return new ChaosSetting.Page<>("block_entity_rendering_individual", Component.translatable("chaoslib.sodium.page.block_entity_rendering_individual"), groups);
    }

    private static ChaosSetting.Group<ChaosLibClientOptions> objectGroup(ChaosSodiumBlockEntityOptionRegistry.Entry entry) {
        String path = "sodium/object/" + entry.optionPath();
        String key = entry.key();
        ChaosSetting<ChaosLibClientOptions> enabled = new ChaosSetting.Toggle<>(path + "/enabled", entry.displayName(), optionTooltip("object_override"), ChaosSettingImpact.HIGH, false, true, options -> options.sodium.getOrCreateObjectOverride(key).enabled, (options, value) -> options.sodium.getOrCreateObjectOverride(key).enabled = value);
        ChaosSetting<ChaosLibClientOptions> skinning = new ChaosSetting.Choice<>(path + "/gpu_skinning", optionName("skinning_mode"), optionTooltip("skinning_mode"), ChaosSettingImpact.HIGH, ChaosSodiumGpuSkinningMode.class, ChaosSodiumGpuSkinningMode.AUTO, ChaosSodiumGpuSkinningMode::displayText, true, true, options -> options.sodium.getOrCreateObjectOverride(key).gpuSkinningMode, (options, value) -> options.sodium.getOrCreateObjectOverride(key).gpuSkinningMode = value);
        return new ChaosSetting.Group<>(path, entry.displayName(), List.of(enabled, skinning));
    }

    /** Applies settings edited on a copy of the config. */
    public static void save(ChaosLibClientOptions edited) {
        // The block list screen applies its own changes; this copy may predate them.
        edited.rendering.disabledBlockEntityVisuals = ChaosLibClientConfig.rendering().disabledBlockEntityVisuals;
        ChaosLibClientConfig.apply(edited);
    }

    private static ChaosSetting<ChaosLibClientOptions> toggle(String path, String key, ChaosSettingImpact impact, boolean defaultValue, Predicate<ChaosLibClientOptions> get, BiConsumer<ChaosLibClientOptions, Boolean> set) {
        return new ChaosSetting.Toggle<>(path, optionName(key), optionTooltip(key), impact, defaultValue, false, get, set);
    }

    private static Component optionName(String key) {
        return Component.translatable(OPTION_KEY + key);
    }

    private static Component optionTooltip(String key) {
        return Component.translatable(OPTION_KEY + key + ".tooltip");
    }

    private static Component formatBlockDistance(int value) {
        if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED) return optionName("block_render_distance.unlimited");
        if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_CHUNKS) return optionName("block_render_distance.chunks");
        return Component.translatable(OPTION_KEY + "block_render_distance.value", value);
    }
}

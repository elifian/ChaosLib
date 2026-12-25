package dev.elifian.chaoslib.common.config;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumBlockEntitySettings;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderDispatch;
import dev.elifian.chaoslib.core.config.ChaosJson5Config;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import net.minecraft.world.level.block.entity.BlockEntityType;

@ClientOnly
public final class ChaosLibClientConfig {
    private static final ChaosJson5Config<ChaosLibClientOptions> FILE = new ChaosJson5Config<>(Services.PLATFORM.configDirectory().resolve("chaoslib"), "chaoslib-client", "ChaosLib client settings: rendering, Sodium options, per-object overrides.", ChaosLibClientOptions.class, ChaosLibClientOptions::new);
    private static final Gson GSON = new Gson();
    private static ChaosLibClientOptions options = new ChaosLibClientOptions();
    // Every option but the block entity visual switches, as the level renderer last loaded them. Kept as a tree rather
    // than compared with options, which Sodium's page edits in place before it applies them.
    private static JsonElement rendererOptions;
    private static boolean loaded;
    private static long version;

    private ChaosLibClientConfig() {
    }

    public static void load() {
        if (loaded) return;

        loaded = true;
        options = sanitize(FILE.load());
        FILE.save(options);
        ChaosBlockEntityVisuals.configure(options.rendering);
        rendererOptions = rendererOptions(options);
    }

    public static ChaosLibClientOptions get() {
        load();
        return options;
    }

    public static ChaosLibSodiumOptions sodium() {
        return get().sodium;
    }

    public static ChaosLibRenderingOptions rendering() {
        return get().rendering;
    }

    public static long version() {
        load();
        return version;
    }

    public static void apply(ChaosLibClientOptions updatedOptions) {
        ChaosLibClientOptions sanitized = sanitize(updatedOptions.copy());
        // Sodium's page keeps a reference to this instance, so its values are replaced in place.
        options.rendering = sanitized.rendering;
        options.sodium = sanitized.sodium;
        version++;
        FILE.save(options);
        invalidateRuntimeState();
    }

    private static ChaosLibClientOptions sanitize(ChaosLibClientOptions value) {
        if (value.rendering == null) value.rendering = new ChaosLibRenderingOptions();
        if (value.rendering.amdRenderingSafetyMode == null) {
            value.rendering.amdRenderingSafetyMode = ChaosAmdRenderingSafetyMode.AUTO;
        }
        value.rendering.lightVolumeRadiusSections = Mth.clamp(value.rendering.lightVolumeRadiusSections, 2, 16);
        value.rendering.lightVolumeUpdateBudgetMicros = Mth.clamp(value.rendering.lightVolumeUpdateBudgetMicros, 250, 20_000);
        value.rendering.coloredLightBudgetMicros = Mth.clamp(value.rendering.coloredLightBudgetMicros, 250, 20_000);
        value.rendering.footPlantingDistance = Mth.clamp(value.rendering.footPlantingDistance, 8, 128);
        value.rendering.blockRenderDistance = Mth.clamp(value.rendering.blockRenderDistance, ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP, ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED);
        if (value.rendering.disabledBlockEntityVisuals == null) value.rendering.disabledBlockEntityVisuals = new ArrayList<>();
        value.rendering.disabledBlockEntityVisuals.removeIf(Objects::isNull);

        if (value.sodium == null) value.sodium = new ChaosLibSodiumOptions();
        sanitizeSodium(value.sodium);
        return value;
    }

    private static void sanitizeSodium(ChaosLibSodiumOptions value) {
        if (value.objectOverrides == null) {
            value.objectOverrides = new LinkedHashMap<>();
        } else {
            value.objectOverrides.values().removeIf(Objects::isNull);
            value.objectOverrides.values().forEach(override -> {
                if (override.gpuSkinningMode == null) override.gpuSkinningMode = ChaosSodiumGpuSkinningMode.AUTO;
            });
        }
    }

    private static void invalidateRuntimeState() {
        ChaosBlockEntityRenderDispatch.setDiagnosticsEnabled(options.sodium.showDebugOverlay);
        ChaosSodiumBlockEntitySettings.clearRuntimeCache();
        ChaosGpuBoneResolveDispatcher.invalidateAll();
        Set<BlockEntityType<?>> switched = ChaosBlockEntityVisuals.configure(options.rendering);
        JsonElement renderer = rendererOptions(options);
        // A change of the visual switches alone hands the switched types over section by section, with no frame where
        // a block entity is missing; any other change reloads the level renderer.
        if (renderer.equals(rendererOptions)) {
            ChaosEngine.blockEntities().switchTypes(switched);
            return;
        }
        rendererOptions = renderer;
        Minecraft client = Minecraft.getInstance();
//#if MC >= 26.3
        //$$ if (client.levelExtractor != null) client.levelExtractor.allChanged();
//#else
        if (client.levelRenderer != null) client.levelRenderer.allChanged();
//#endif
    }

    private static JsonElement rendererOptions(ChaosLibClientOptions value) {
        ChaosLibClientOptions renderer = value.copy();
        renderer.rendering.blockEntityVisuals = true;
        renderer.rendering.disabledBlockEntityVisuals = new ArrayList<>();
        return GSON.toJsonTree(renderer);
    }
}

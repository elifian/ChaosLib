package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumBlockEntitySettings;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkBackend;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuShaderPackRenderer;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderDispatch;
import net.minecraft.client.Minecraft;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import java.util.LinkedHashMap;
import java.util.Objects;

@ClientOnly
public final class ChaosLibClientConfig {
    private static final ChaosJson5Config<ChaosLibClientOptions> FILE = new ChaosJson5Config<>(
            Services.PLATFORM.configDirectory().resolve("chaoslib"), "chaoslib-client",
            "ChaosLib client settings: rendering, Sodium options, per-object overrides.",
            ChaosLibClientOptions.class, ChaosLibClientOptions::new);
    private static ChaosLibClientOptions options = new ChaosLibClientOptions();
    private static boolean loaded;
    private static long version;

    private ChaosLibClientConfig() {
    }

    public static void load() {
        if (loaded) {
            return;
        }

        loaded = true;
        options = sanitize(FILE.load());
        FILE.save(options);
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
//#if MC >= 1.21.1
    }

    public static ChaosLibAdditionalOptions additional() {
        return get().additional;
//#endif
    }

    public static long version() {
        load();
        return version;
    }

    public static void apply(ChaosLibClientOptions updatedOptions) {
        options = sanitize(updatedOptions.copy());
        version++;
        FILE.save(options);
        invalidateRuntimeState();
    }

    private static ChaosLibClientOptions sanitize(ChaosLibClientOptions value) {
        if (value.rendering == null) {
            value.rendering = new ChaosLibRenderingOptions();
        }
        if (value.rendering.amdRenderingSafetyMode == null) {
            value.rendering.amdRenderingSafetyMode = ChaosAmdRenderingSafetyMode.AUTO;
        }
        if (value.rendering.graphicsApi == null) {
            value.rendering.graphicsApi = ChaosLibRenderingOptions.DEFAULT_GRAPHICS_API;
        }
        value.rendering.lightVolumeRadiusSections = Math.max(2, Math.min(16,
                value.rendering.lightVolumeRadiusSections));
        value.rendering.lightVolumeUpdateBudgetMicros = Math.max(250, Math.min(20_000,
                value.rendering.lightVolumeUpdateBudgetMicros));
        value.rendering.coloredLightBudgetMicros = Math.max(250, Math.min(20_000,
                value.rendering.coloredLightBudgetMicros));
        value.rendering.blockRenderDistance = Math.max(ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP,
                Math.min(ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED,
                        value.rendering.blockRenderDistance));

        if (value.sodium == null) {
            value.sodium = new ChaosLibSodiumOptions();
        }
        sanitizeSodium(value.sodium);
        return value;
    }

    private static void sanitizeSodium(ChaosLibSodiumOptions value) {
        if (value.objectOverrides == null) {
            value.objectOverrides = new LinkedHashMap<>();
        } else {
            value.objectOverrides.values().removeIf(Objects::isNull);
            value.objectOverrides.values().forEach(override -> {
                if (override.gpuSkinningMode == null) {
                    override.gpuSkinningMode = ChaosSodiumGpuSkinningMode.AUTO;
                }
            });
        }
    }

    private static void invalidateRuntimeState() {
        ChaosVkBackend.sync();
        ChaosBlockEntityRenderDispatch.setDiagnosticsEnabled(options.sodium.showDebugOverlay);
        ChaosSodiumBlockEntitySettings.clearRuntimeCache();
        ChaosGpuShaderPackRenderer.invalidateAll();
        ChaosGpuBoneResolveDispatcher.invalidateAll();
        Minecraft client = Minecraft.getInstance();
        if (client.levelRenderer != null) {
            client.levelRenderer.allChanged();
        }
    }
}

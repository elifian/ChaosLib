package dev.elifian.chaoslib.core.config;

import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkBackend;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;

@ClientOnly
public final class ChaosCoreConfig {
    private static ChaosJson5Config<ChaosCoreOptions> file;
    private static ChaosCoreOptions options;

    private ChaosCoreConfig() {
    }

    public static ChaosCoreOptions get() {
        if (options == null) {
            file = new ChaosJson5Config<>(Minecraft.getInstance().gameDirectory.toPath().resolve("config/chaoslib"),
                    "chaoslib-core", "ChaosLib Core settings: the GPU backend of ChaosLib and its addons.",
                    ChaosCoreOptions.class, ChaosCoreOptions::new);
            options = file.load();
            if (options.graphicsApi == null) {
                options.graphicsApi = ChaosCoreOptions.DEFAULT_GRAPHICS_API;
            }
//#if MC >= 1.21.1
            if (options.additional == null) {
                options.additional = new ChaosAdditionalOptions();
            }
//#endif
            file.save(options);
        }
        return options;
    }

    public static void save() {
        ChaosCoreOptions current = get();
        file.save(current);
        apply();
    }

    public static void apply() {
        ChaosVkBackend.select(get().graphicsApi == ChaosGraphicsApi.VULKAN);
    }
}

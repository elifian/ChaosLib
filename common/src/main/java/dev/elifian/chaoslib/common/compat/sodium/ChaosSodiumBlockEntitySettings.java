package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibObjectOverride;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@ClientOnly
public final class ChaosSodiumBlockEntitySettings {
    private static final ConcurrentMap<Class<?>, RuntimeSettings> RUNTIME_SETTINGS = new ConcurrentHashMap<>();

    private ChaosSodiumBlockEntitySettings() {
    }

    public static ChaosSodiumGpuSkinningMode resolveGpuSkinningMode(BlockEntity blockEntity) {
        return runtimeSettings(blockEntity.getClass()).gpuSkinningMode();
    }

    public static void clearRuntimeCache() {
        RUNTIME_SETTINGS.clear();
    }

    private static RuntimeSettings runtimeSettings(Class<?> blockEntityClass) {
        long version = ChaosLibClientConfig.version();
        RuntimeSettings cached = RUNTIME_SETTINGS.get(blockEntityClass);
        if (cached != null && cached.version() == version) {
            return cached;
        }

        RuntimeSettings resolved = RuntimeSettings.create(blockEntityClass, version);
        RUNTIME_SETTINGS.put(blockEntityClass, resolved);
        return resolved;
    }

    private record RuntimeSettings(long version, ChaosSodiumGpuSkinningMode gpuSkinningMode) {
        static RuntimeSettings create(Class<?> blockEntityClass, long version) {
            ChaosSodiumBlockEntityOptionRegistry.Entry entry =
                    ChaosSodiumBlockEntityOptionRegistry.get(blockEntityClass.getName());
            ChaosLibObjectOverride override = entry == null
                    ? null
                    : ChaosLibClientConfig.sodium().objectOverrides.get(entry.key());
            boolean enabled = override != null && override.enabled;
            ChaosSodiumGpuSkinningMode mode = enabled && override.gpuSkinningMode != null
                    ? override.gpuSkinningMode
                    : ChaosSodiumGpuSkinningMode.AUTO;
            return new RuntimeSettings(version, mode);
        }
    }
}

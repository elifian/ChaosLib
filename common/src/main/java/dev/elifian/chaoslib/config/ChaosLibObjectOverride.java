package dev.elifian.chaoslib.config;

import dev.elifian.chaoslib.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.platform.ClientOnly;

@ClientOnly
public final class ChaosLibObjectOverride {
    public boolean enabled;
    public ChaosSodiumGpuSkinningMode gpuSkinningMode = ChaosSodiumGpuSkinningMode.AUTO;

    public ChaosLibObjectOverride copy() {
        ChaosLibObjectOverride copy = new ChaosLibObjectOverride();
        copy.enabled = this.enabled;
        copy.gpuSkinningMode = this.gpuSkinningMode;
        return copy;
    }
}

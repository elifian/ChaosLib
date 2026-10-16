package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosConfigComment;

@ClientOnly
public final class ChaosLibObjectOverride {
    @ChaosConfigComment("Use the settings below instead of the mod defaults.")
    public boolean enabled;
    @ChaosConfigComment("Animation path: AUTO, FORCE_GPU or FORCE_CPU.")
    public ChaosSodiumGpuSkinningMode gpuSkinningMode = ChaosSodiumGpuSkinningMode.AUTO;

    public ChaosLibObjectOverride copy() {
        ChaosLibObjectOverride copy = new ChaosLibObjectOverride();
        copy.enabled = this.enabled;
        copy.gpuSkinningMode = this.gpuSkinningMode;
        return copy;
    }
}

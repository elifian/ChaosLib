package dev.elifian.chaoslib.config;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibRenderingOptions {
    public ChaosAmdRenderingSafetyMode amdRenderingSafetyMode = ChaosAmdRenderingSafetyMode.AUTO;

    public boolean shaderPackInlineSkinning = true;

    public boolean retainedGpuPoses = true;

    public ChaosLibRenderingOptions copy() {
        ChaosLibRenderingOptions copy = new ChaosLibRenderingOptions();
        copy.amdRenderingSafetyMode = this.amdRenderingSafetyMode;
        copy.shaderPackInlineSkinning = this.shaderPackInlineSkinning;
        copy.retainedGpuPoses = this.retainedGpuPoses;
        return copy;
    }
}

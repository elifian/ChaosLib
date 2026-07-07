package dev.elifian.chaoslib.config;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibRenderingOptions {
    public ChaosAmdRenderingSafetyMode amdRenderingSafetyMode = ChaosAmdRenderingSafetyMode.AUTO;

    public ChaosLibRenderingOptions copy() {
        ChaosLibRenderingOptions copy = new ChaosLibRenderingOptions();
        copy.amdRenderingSafetyMode = this.amdRenderingSafetyMode;
        return copy;
    }
}

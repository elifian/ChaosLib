package dev.elifian.chaoslib.config;

import dev.elifian.chaoslib.compat.embeddium.ChaosEmbeddiumGpuSkinningMode;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibObjectOverride {
    public boolean enabled;
    public int freezeRadius;
    public int modelDataRadius;
    public boolean keepAnimatedBones;
    public ChaosEmbeddiumGpuSkinningMode gpuSkinningMode = ChaosEmbeddiumGpuSkinningMode.AUTO;

    public ChaosLibObjectOverride(int freezeRadius, int modelDataRadius) {
        this.freezeRadius = freezeRadius;
        this.modelDataRadius = modelDataRadius;
    }

    public ChaosLibObjectOverride copy() {
        ChaosLibObjectOverride copy = new ChaosLibObjectOverride(this.freezeRadius, this.modelDataRadius);
        copy.enabled = this.enabled;
        copy.keepAnimatedBones = this.keepAnimatedBones;
        copy.gpuSkinningMode = this.gpuSkinningMode;
        return copy;
    }
}

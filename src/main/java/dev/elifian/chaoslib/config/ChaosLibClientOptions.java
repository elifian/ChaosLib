package dev.elifian.chaoslib.config;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibClientOptions {
    public boolean dependenciesRemoved;
    public ChaosLibRenderingOptions rendering = new ChaosLibRenderingOptions();
    public ChaosLibEmbeddiumOptions embeddium = new ChaosLibEmbeddiumOptions();
    public ChaosLibAdditionalOptions additional = new ChaosLibAdditionalOptions();

    public ChaosLibClientOptions copy() {
        ChaosLibClientOptions copy = new ChaosLibClientOptions();
        copy.dependenciesRemoved = this.dependenciesRemoved;
        copy.rendering = this.rendering.copy();
        copy.embeddium = this.embeddium.copy();
        copy.additional = this.additional.copy();
        return copy;
    }
}

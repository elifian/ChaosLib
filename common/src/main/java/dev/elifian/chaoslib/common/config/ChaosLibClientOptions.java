package dev.elifian.chaoslib.common.config;


import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosLibClientOptions {
    @ChaosConfigComment("Rendering of ChaosLib models and lights.")
    public ChaosLibRenderingOptions rendering = new ChaosLibRenderingOptions();
    @ChaosConfigComment("Options shown on the ChaosLib page of Sodium video settings.")
    public ChaosLibSodiumOptions sodium = new ChaosLibSodiumOptions();
//#if MC >= 1.21.1
    @ChaosConfigComment("Interface tweaks.")
    public ChaosLibAdditionalOptions additional = new ChaosLibAdditionalOptions();
//#endif

    public ChaosLibClientOptions copy() {
        ChaosLibClientOptions copy = new ChaosLibClientOptions();
        copy.rendering = this.rendering.copy();
        copy.sodium = this.sodium.copy();
//#if MC >= 1.21.1
        copy.additional = this.additional.copy();
//#endif
        return copy;
    }
}

package dev.elifian.chaoslib.config;


import dev.elifian.chaoslib.platform.ClientOnly;

@ClientOnly
public final class ChaosLibClientOptions {
    public ChaosLibRenderingOptions rendering = new ChaosLibRenderingOptions();
    public ChaosLibSodiumOptions sodium = new ChaosLibSodiumOptions();
//#if MC >= 1.21.1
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

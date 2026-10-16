package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosConfigComment;

@ClientOnly
public final class ChaosLibClientOptions {
    @ChaosConfigComment("Rendering of ChaosLib models and lights.")
    public ChaosLibRenderingOptions rendering = new ChaosLibRenderingOptions();
    @ChaosConfigComment("Options shown on the ChaosLib page of Sodium video settings.")
    public ChaosLibSodiumOptions sodium = new ChaosLibSodiumOptions();

    public ChaosLibClientOptions copy() {
        ChaosLibClientOptions copy = new ChaosLibClientOptions();
        copy.rendering = this.rendering.copy();
        copy.sodium = this.sodium.copy();
        return copy;
    }
}

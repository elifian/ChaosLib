package dev.elifian.chaoslib.core.config;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosCoreOptions {
    @ChaosConfigComment("Build shader programs missing from the program cache in helper processes, so loading a shader pack does not stall the game. Each running helper takes about 350 MB of memory; they close 10 seconds after the last build.")
    public boolean shaderCompileHelpers = true;
//#if MC >= 1.21.1
    //$$ @ChaosConfigComment("Interface tweaks.")
    //$$ public ChaosAdditionalOptions additional = new ChaosAdditionalOptions();
//#endif
}

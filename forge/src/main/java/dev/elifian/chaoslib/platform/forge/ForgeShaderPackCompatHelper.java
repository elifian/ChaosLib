package dev.elifian.chaoslib.platform.forge;

import dev.elifian.chaoslib.compat.iris.ChaosShaderPackPrograms;
import dev.elifian.chaoslib.compat.iris.IrisBridge;
import dev.elifian.chaoslib.compat.iris.LegacyIrisBridgeProvider;
import dev.elifian.chaoslib.platform.Services;
import dev.elifian.chaoslib.platform.services.ShaderPackCompatHelper;

public final class ForgeShaderPackCompatHelper implements ShaderPackCompatHelper {
    @Override
    public void registerIfAvailable() {
        if (!Services.PLATFORM.isModLoaded("oculus")) {
            return;
        }
        LegacyIrisBridgeProvider provider = new LegacyIrisBridgeProvider();
        IrisBridge.setProvider(provider);
        ChaosShaderPackPrograms.setProvider(provider);
    }
}

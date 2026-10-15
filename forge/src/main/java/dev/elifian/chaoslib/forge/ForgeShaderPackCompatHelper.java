package dev.elifian.chaoslib.forge;

import dev.elifian.chaoslib.common.compat.iris.ChaosShaderPackPrograms;
import dev.elifian.chaoslib.common.compat.iris.IrisBridge;
import dev.elifian.chaoslib.common.compat.iris.LegacyIrisBridgeProvider;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.platform.services.ShaderPackCompatHelper;

@Deprecated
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

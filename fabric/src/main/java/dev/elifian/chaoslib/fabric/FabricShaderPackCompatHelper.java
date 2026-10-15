//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.fabric;
//$$
//$$ import dev.elifian.chaoslib.common.compat.iris.ChaosShaderPackPrograms;
//$$ import dev.elifian.chaoslib.common.compat.iris.IrisBridge;
//$$ import dev.elifian.chaoslib.common.compat.iris.LegacyIrisBridgeProvider;
//$$ import dev.elifian.chaoslib.common.platform.Services;
//$$ import dev.elifian.chaoslib.common.platform.services.ShaderPackCompatHelper;
//$$
//$$ @Deprecated
//$$ public final class FabricShaderPackCompatHelper implements ShaderPackCompatHelper {
    //$$ @Override
    //$$ public void registerIfAvailable() {
        //$$ if (!Services.PLATFORM.isModLoaded("iris")) {
            //$$ return;
        //$$ }
        //$$ LegacyIrisBridgeProvider provider = new LegacyIrisBridgeProvider();
        //$$ IrisBridge.setProvider(provider);
        //$$ ChaosShaderPackPrograms.setProvider(provider);
    //$$ }
//$$ }
//#endif

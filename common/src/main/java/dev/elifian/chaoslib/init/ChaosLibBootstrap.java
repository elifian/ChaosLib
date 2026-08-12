package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.api.example.IrisCustomShaderExample;
import dev.elifian.chaoslib.client.resource.ChaosLibClientReloadManager;
//#if MC >= 1.21.1
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumCompatBootstrap;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumDebugOverlay;
//#endif
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.config.ChaosLibCommonConfig;
//#if MC < 1.21.1
//$$ import dev.elifian.chaoslib.compat.sodium.ChaosGpuSkinningDebugLog;
//$$ import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneResolveDispatcher;
//#endif
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.gpu.shader.ChaosGuiShaderManager;
import dev.elifian.chaoslib.model.baked.StaticGeoModelAutoDiscovery;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.Services;
import dev.elifian.chaoslib.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.loading.GeoModelLoader;
import dev.elifian.chaoslib.molang.query.render.MolangRenderQueryProvider;
import net.minecraft.client.Minecraft;
import dev.elifian.chaoslib.network.GeoClientPacketDispatcher;
import dev.elifian.chaoslib.multipart.registry.GeoMultipartDefinitionClientSync;
import dev.elifian.chaoslib.client.multipart.GeoMultipartPoseClientHandler;
import dev.elifian.chaoslib.client.animation.GeoAnimationClientHandler;

/** Everything ChaosLib sets up, in the order it must happen. */
public final class ChaosLibBootstrap {
    private ChaosLibBootstrap() {
    }

    public static void init() {
        ChaosLibCommonConfig.load();
        ChaosNetworkRegistrations.register();
        ChaosNetworkRegistrations.registerClientbound();
        if (ChaosLibCommonConfig.examplesEnabled()) {
            ChaosExampleRegistrations.register();
        }
    }

    @ClientOnly
    public static void initClient() {
        GeoClientPacketDispatcher.bind(
                GeoMultipartDefinitionClientSync::handleManifest,
                GeoMultipartDefinitionClientSync::handleChunk,
                GeoMultipartPoseClientHandler::handle,
                GeoAnimationClientHandler::handle
        );
        GeoModelLoader.setClientResourceManager(() -> Minecraft.getInstance().getResourceManager());
        GeoAnimationLoader.setClientResourceManager(() -> Minecraft.getInstance().getResourceManager());
        GeoAnimationRuntime.setRenderQueryProviderFactory(MolangRenderQueryProvider::new);
        Services.NETWORK.activateClientReceivers();
        ChaosLibClientConfig.load();
        StaticGeoModelAutoDiscovery.ensureDiscovered();

        Services.CLIENT_LIFECYCLE.onRegisterShaders(registry -> {
            ChaosGpuRuntimePolicy.initialize();
            ChaosGpuShaderManager.registerShaders(registry);
            ChaosGuiShaderManager.registerShaders(registry);
            if (ChaosLibCommonConfig.examplesEnabled()) {
                IrisCustomShaderExample.registerShader(registry);
            }
            try {
                ChaosGpuBoneResolveDispatcher.prewarm();
            } catch (RuntimeException ignored) {
            }
        });
        Services.CLIENT_LIFECYCLE.onClientResourceReload(ChaosLibClientReloadManager::reload);
//#if MC >= 1.21.1
        Services.CLIENT_LIFECYCLE.registerDebugOverlay(ChaosSodiumDebugOverlay::renderOverlay);
//#else
        //$$ Services.CLIENT_LIFECYCLE.registerDebugOverlay(ChaosGpuSkinningDebugLog::renderOverlay);
//#endif

        if (ChaosLibCommonConfig.examplesEnabled()) {
            ChaosExampleRegistrations.registerRenderers();
        }
        ChaosClientRenderRegistrar.register();
//#if MC >= 1.21.1
        ChaosSodiumCompatBootstrap.registerIfAvailable();
//#else
//$$
        //$$ Services.SHADER_PACK_COMPAT.registerIfAvailable();
//#endif
    }
}

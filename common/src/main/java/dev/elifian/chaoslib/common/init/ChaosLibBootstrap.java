package dev.elifian.chaoslib.common.init;

import dev.elifian.chaoslib.common.api.blockdata.BlockDataBlockEntity;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataContainerBlock;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworks;
//#if MC < 26.3
import dev.elifian.chaoslib.common.api.example.IrisCustomShaderExample;
//#endif
import dev.elifian.chaoslib.common.client.animation.GeoAnimationClientHandler;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartPoseClientHandler;
import dev.elifian.chaoslib.common.client.resource.ChaosLibClientReloadManager;
//#if MC < 1.21.1
import dev.elifian.chaoslib.common.compat.sodium.ChaosGpuSkinningDebugLog;
//#endif
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumCompatBootstrap;
//#if MC >= 1.21.1
//$$ import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumDebugOverlay;
//#endif
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibCommonConfig;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuRuntimePolicy;
//#if MC < 26.3
import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderManager;
//#endif
import dev.elifian.chaoslib.common.gpu.shader.ChaosGuiShaderManager;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.locomotion.GeoWalkerClientHandler;
import dev.elifian.chaoslib.common.molang.query.render.MolangRenderQueryProvider;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionClientSync;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartChunkTickets;
//#endif
import dev.elifian.chaoslib.common.network.GeoClientPacketDispatcher;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.renderer.hook.ChaosLibTickSpreadPolicy;
import dev.elifian.chaoslib.common.tick.ChaosClientTickSpreader;
import net.minecraft.client.Minecraft;

public final class ChaosLibBootstrap {
    private ChaosLibBootstrap() {
    }

    public static void init() {
        ChaosLibCommonConfig.load();
        Services.REGISTRATION.registerBlockEntityTypePerBlock(block -> block instanceof BlockDataContainerBlock, BlockDataBlockEntity::of, BlockDataBlockEntity::bindType);
        BlockNetworks.bootstrap();
//#if MC >= 26.3
        //$$ GeoMultipartChunkTickets.bootstrap();
//#endif
        ChaosNetworkRegistrations.register();
        ChaosNetworkRegistrations.registerClientbound();
        if (ChaosLibCommonConfig.examplesEnabled()) ChaosExampleRegistrations.register();
    }

    @ClientOnly
    public static void initClient() {
        GeoClientPacketDispatcher.bind(GeoMultipartDefinitionClientSync::handleManifest, GeoMultipartDefinitionClientSync::handleChunk, GeoMultipartPoseClientHandler::handle, GeoAnimationClientHandler::handle, GeoWalkerClientHandler::handle);
        GeoModelLoader.setClientResourceManager(() -> Minecraft.getInstance().getResourceManager());
        GeoAnimationLoader.setClientResourceManager(() -> Minecraft.getInstance().getResourceManager());
        GeoAnimationRuntime.setRenderQueryProviderFactory(MolangRenderQueryProvider::new);
        Services.NETWORK.activateClientReceivers();
        ChaosLibClientConfig.load();
        ChaosClientTickSpreader.setPolicy(new ChaosLibTickSpreadPolicy());

        registerShaders();
        Services.CLIENT_LIFECYCLE.onClientResourceReload(ChaosLibClientReloadManager::reload);
        registerDebugOverlay();

        if (ChaosLibCommonConfig.examplesEnabled()) ChaosExampleRegistrations.registerRenderers();
        ChaosClientRenderRegistrar.register();
        registerShaderPackCompat();
    }

    @ClientOnly
    private static void registerShaders() {
//#if MC >= 26.3
        //$$ Services.CLIENT_LIFECYCLE.onRegisterShaders(ChaosGuiShaderManager::registerShaders);
        //$$ Services.CLIENT_LIFECYCLE.onClientResourceReload(resourceManager -> {
            //$$ ChaosGpuRuntimePolicy.initialize();
            //$$ try {
                //$$ ChaosGpuBoneResolveDispatcher.prewarm();
            //$$ } catch (RuntimeException ignored) {
            //$$ }
        //$$ });
//#else
        Services.CLIENT_LIFECYCLE.onRegisterShaders(registry -> {
            ChaosGpuRuntimePolicy.initialize();
            ChaosGpuShaderManager.registerShaders(registry);
            ChaosGuiShaderManager.registerShaders(registry);
            if (ChaosLibCommonConfig.examplesEnabled()) IrisCustomShaderExample.registerShader(registry);
            try {
                ChaosGpuBoneResolveDispatcher.prewarm();
            } catch (RuntimeException ignored) {
            }
        });
//#endif
    }

    @ClientOnly
    private static void registerDebugOverlay() {
//#if MC >= 1.21.1
        //$$ Services.CLIENT_LIFECYCLE.registerDebugOverlay(ChaosSodiumDebugOverlay::renderOverlay);
//#else
        Services.CLIENT_LIFECYCLE.registerDebugOverlay(ChaosGpuSkinningDebugLog::renderOverlay);
//#endif
    }

    @ClientOnly
    private static void registerShaderPackCompat() {
//#if MC >= 1.21.1
        //$$ ChaosSodiumCompatBootstrap.registerIfAvailable();
//#else
        Services.SHADER_PACK_COMPAT.registerIfAvailable();
//#endif
    }
}

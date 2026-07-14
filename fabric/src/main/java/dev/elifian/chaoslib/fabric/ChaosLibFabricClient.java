package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.client.resource.ChaosLibClientReloadManager;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumCompatBootstrap;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.gpu.shader.ChaosGuiShaderManager;
import dev.elifian.chaoslib.model.baked.StaticGeoModelAutoDiscovery;
import dev.elifian.chaoslib.platform.render.ChaosShaderRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;

import java.io.IOException;

public final class ChaosLibFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ChaosLibClientConfig.load();
        StaticGeoModelAutoDiscovery.ensureDiscovered();

        CoreShaderRegistrationCallback.EVENT.register(context -> {
            ChaosGpuRuntimePolicy.initialize();
            ChaosShaderRegistry registry = (id, vertexFormat, onLoaded) -> {
                try {
                    context.register(id, vertexFormat, onLoaded::accept);
                } catch (IOException exception) {
                    throw new IllegalStateException("Failed to register ChaosLib shader " + id, exception);
                }
            };

            ChaosGpuShaderManager.registerShaders(registry);
            ChaosGuiShaderManager.registerShaders(registry);
        });

        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new ChaosLibResourceReloadListener());
        ChaosSodiumCompatBootstrap.registerIfAvailable();
    }

    private static final class ChaosLibResourceReloadListener implements SimpleSynchronousResourceReloadListener {
        private static final ResourceLocation ID = ChaosLib.id("client_reload");

        @Override
        public ResourceLocation getFabricId() {
            return ID;
        }

        @Override
        public void onResourceManagerReload(ResourceManager resourceManager) {
            ChaosLibClientReloadManager.reload(resourceManager);
        }
    }
}

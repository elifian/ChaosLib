package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
import dev.elifian.chaoslib.common.platform.services.ClientLifecycle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.platform.render.ChaosGpuShaderRegistry;
//$$ import java.util.ArrayList;
//$$ import java.util.List;
//$$ import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//$$ import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
//$$ import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
//#else
import java.io.IOException;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
//#endif
//#if MC >= 1.21.1
//$$ import net.minecraft.client.DeltaTracker;
//#endif
//#if MC >= 1.21.1 && MC < 26.3
//$$ import net.minecraft.client.Minecraft;
//#endif

public final class FabricClientLifecycle implements ClientLifecycle {
//#if MC >= 26.3
    //$$ private static final ChaosGpuShaderRegistry SHADER_REGISTRY = new ChaosGpuShaderRegistry();
    //$$ private static final List<Consumer<ChaosShaderRegistry>> SHADER_CALLBACKS = new ArrayList<>();
    //$$ private static final List<Consumer<ResourceManager>> RELOAD_CALLBACKS = new ArrayList<>();
//$$
    //$$ public static void bind() {
        //$$ ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(ChaosLib.id("client_reload"), (ResourceManagerReloadListener) FabricClientLifecycle::reloadResources);
    //$$ }
//$$
    //$$ private static void reloadResources(ResourceManager resourceManager) {
        //$$ SHADER_REGISTRY.reload(SHADER_CALLBACKS);
        //$$ RELOAD_CALLBACKS.forEach(callback -> callback.accept(resourceManager));
    //$$ }
//$$
    //$$ @Override
    //$$ public void onRegisterShaders(Consumer<ChaosShaderRegistry> callback) {
        //$$ SHADER_CALLBACKS.add(callback);
    //$$ }
//$$
    //$$ @Override
    //$$ public void onClientResourceReload(Consumer<ResourceManager> callback) {
        //$$ RELOAD_CALLBACKS.add(callback);
    //$$ }
//$$
    //$$ @Override
    //$$ public void registerDebugOverlay(BiConsumer<GuiGraphics, DeltaTracker> renderer) {
        //$$ HudElementRegistry.addLast(ChaosLib.id("debug_overlay"), renderer::accept);
    //$$ }
//#else
    @Override
    public void onRegisterShaders(Consumer<ChaosShaderRegistry> callback) {
        CoreShaderRegistrationCallback.EVENT.register(context -> callback.accept((id, vertexFormat, onLoaded) -> {
            try {
                context.register(id, vertexFormat, onLoaded::accept);
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to register ChaosLib shader " + id, exception);
            }
        }));
    }

    @Override
    public void onClientResourceReload(Consumer<ResourceManager> callback) {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return ChaosLib.id("client_reload");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager resourceManager) {
                        callback.accept(resourceManager);
                    }
                });
    }
//#endif

//#if MC >= 1.21.1 && MC < 26.3
    //$$ @Override
    //$$ public void registerDebugOverlay(BiConsumer<GuiGraphics, DeltaTracker> renderer) {
        //$$ HudRenderCallback.EVENT.register((graphics, deltaTracker) -> renderer.accept(graphics, Minecraft.getInstance().getTimer()));
    //$$ }
//#endif

//#if MC < 1.21.1
    @Override
    public void registerDebugOverlay(BiConsumer<GuiGraphics, Float> renderer) {
        HudRenderCallback.EVENT.register(renderer::accept);
    }
//#endif
}

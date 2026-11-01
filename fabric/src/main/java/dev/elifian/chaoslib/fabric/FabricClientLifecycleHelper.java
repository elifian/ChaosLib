package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
import dev.elifian.chaoslib.common.platform.services.ClientLifecycleHelper;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
//#if MC >= 1.21.1
//$$ import net.minecraft.client.DeltaTracker;
//$$ import net.minecraft.client.Minecraft;
//#endif

public final class FabricClientLifecycleHelper implements ClientLifecycleHelper {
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

//#if MC >= 1.21.1
    //$$ @Override
    //$$ public void registerDebugOverlay(BiConsumer<GuiGraphics, DeltaTracker> renderer) {
        //$$ HudRenderCallback.EVENT.register((graphics, deltaTracker) -> renderer.accept(graphics, Minecraft.getInstance().getTimer()));
    //$$ }
//#else
    @Override
    public void registerDebugOverlay(BiConsumer<GuiGraphics, Float> renderer) {
        HudRenderCallback.EVENT.register(renderer::accept);
    }
//#endif
}

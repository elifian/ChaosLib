package dev.elifian.chaoslib.platform.forge;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.platform.forge.model.ForgeStaticGeoGeometryLoader;
import dev.elifian.chaoslib.platform.render.ChaosShaderRegistry;
import dev.elifian.chaoslib.platform.services.ClientLifecycleHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.IEventBus;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class ForgeClientLifecycleHelper implements ClientLifecycleHelper {
    private static final List<Consumer<ChaosShaderRegistry>> SHADER_CALLBACKS = new ArrayList<>();
    private static final List<Consumer<ResourceManager>> RELOAD_CALLBACKS = new ArrayList<>();
    private static final List<BiConsumer<GuiGraphics, Float>> OVERLAYS = new ArrayList<>();

    public static void bind(IEventBus modEventBus) {
        modEventBus.addListener((RegisterShadersEvent event) -> {
            ChaosShaderRegistry registry = (id, vertexFormat, onLoaded) -> {
                try {
                    event.registerShader(
                            new ShaderInstance(event.getResourceProvider(), id.toString(), vertexFormat),
                            onLoaded::accept);
                } catch (IOException exception) {
                    throw new IllegalStateException("Failed to register ChaosLib shader " + id, exception);
                }
            };

            SHADER_CALLBACKS.forEach(callback -> callback.accept(registry));
        });

        modEventBus.addListener((ModelEvent.RegisterGeometryLoaders event) ->
                event.register("geo_model", ForgeStaticGeoGeometryLoader.INSTANCE));

        modEventBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) resourceManager ->
                        RELOAD_CALLBACKS.forEach(callback -> callback.accept(resourceManager))));

        modEventBus.addListener((RegisterGuiOverlaysEvent event) -> {
            for (BiConsumer<GuiGraphics, Float> overlay : OVERLAYS) {
                event.registerAbove(VanillaGuiOverlay.DEBUG_TEXT.id(), "debug_overlay",
                        (gui, graphics, partialTick, width, height) ->
                                overlay.accept(graphics, partialTick));
            }
        });
    }

    @Override
    public void onRegisterShaders(Consumer<ChaosShaderRegistry> callback) {
        SHADER_CALLBACKS.add(callback);
    }

    @Override
    public void onClientResourceReload(Consumer<ResourceManager> callback) {
        RELOAD_CALLBACKS.add(callback);
    }

    @Override
    public void registerDebugOverlay(BiConsumer<GuiGraphics, Float> renderer) {
        OVERLAYS.add(renderer);
    }
}

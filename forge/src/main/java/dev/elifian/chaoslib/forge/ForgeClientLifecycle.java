package dev.elifian.chaoslib.forge;

import dev.elifian.chaoslib.common.client.screen.ChaosSettingsScreen;
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
import dev.elifian.chaoslib.common.platform.services.ClientLifecycle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class ForgeClientLifecycle implements ClientLifecycle {
    private static final List<Consumer<ChaosShaderRegistry>> SHADER_CALLBACKS = new ArrayList<>();
    private static final List<Consumer<ResourceManager>> RELOAD_CALLBACKS = new ArrayList<>();
    private static final List<BiConsumer<GuiGraphics, Float>> OVERLAYS = new ArrayList<>();

    /** The settings screen is registered here: a lambda in the mod class would load {@code Screen} on a dedicated server. */
    public static void bind(IEventBus modEventBus) {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class, () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new ChaosSettingsScreen(parent)));
        modEventBus.addListener((RegisterShadersEvent event) -> {
            ChaosShaderRegistry registry = (id, vertexFormat, onLoaded) -> {
                try {
                    event.registerShader(new ShaderInstance(event.getResourceProvider(), id.toString(), vertexFormat), onLoaded::accept);
                } catch (IOException exception) {
                    throw new IllegalStateException("Failed to register ChaosLib shader " + id, exception);
                }
            };

            SHADER_CALLBACKS.forEach(callback -> callback.accept(registry));
        });

        modEventBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> RELOAD_CALLBACKS.forEach(callback -> callback.accept(resourceManager))));

        modEventBus.addListener((RegisterGuiOverlaysEvent event) -> {
            for (BiConsumer<GuiGraphics, Float> overlay : OVERLAYS) {
                event.registerAbove(VanillaGuiOverlay.DEBUG_TEXT.id(), "debug_overlay", (gui, graphics, partialTick, width, height) -> overlay.accept(graphics, partialTick));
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

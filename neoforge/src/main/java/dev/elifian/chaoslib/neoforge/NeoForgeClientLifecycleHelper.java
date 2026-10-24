package dev.elifian.chaoslib.neoforge;

import dev.elifian.chaoslib.common.ChaosLib;
//#if MC >= 26.3
import dev.elifian.chaoslib.common.platform.render.ChaosGpuShaderRegistry;
//#endif
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
import dev.elifian.chaoslib.common.platform.services.ClientLifecycleHelper;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#if MC < 26.3
//$$ import net.minecraft.client.renderer.ShaderInstance;
//#endif
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
//#if MC >= 26.3
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
//#else
//$$ import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
//#endif
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
//#if MC < 26.3
//$$ import net.neoforged.neoforge.client.event.RegisterShadersEvent;
//$$ import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
//$$
//$$ import java.io.IOException;
//#endif
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class NeoForgeClientLifecycleHelper implements ClientLifecycleHelper {
//#if MC >= 26.3
    private static final ChaosGpuShaderRegistry SHADER_REGISTRY = new ChaosGpuShaderRegistry();
//#endif
    private static final List<Consumer<ChaosShaderRegistry>> SHADER_CALLBACKS = new ArrayList<>();
    private static final List<Consumer<ResourceManager>> RELOAD_CALLBACKS = new ArrayList<>();
    private static final List<BiConsumer<GuiGraphicsExtractor, DeltaTracker>> OVERLAYS = new ArrayList<>();

    public static void bind(IEventBus modEventBus) {
//#if MC < 26.3
        //$$ modEventBus.addListener(RegisterShadersEvent.class, event -> {
            //$$ ChaosShaderRegistry registry = (id, vertexFormat, onLoaded) -> {
                //$$ try {
                    //$$ event.registerShader(new ShaderInstance(event.getResourceProvider(), id, vertexFormat), onLoaded::accept);
                //$$ } catch (IOException exception) {
                    //$$ throw new IllegalStateException("Failed to register ChaosLib shader " + id, exception);
                //$$ }
            //$$ };
//$$
            //$$ SHADER_CALLBACKS.forEach(callback -> callback.accept(registry));
        //$$ });
//#endif

//#if MC >= 26.3
        modEventBus.addListener(AddClientReloadListenersEvent.class, event -> event.addListener(ChaosLib.id("client_reload"), (ResourceManagerReloadListener) resourceManager -> {
                    SHADER_REGISTRY.reload(SHADER_CALLBACKS);
                    RELOAD_CALLBACKS.forEach(callback -> callback.accept(resourceManager));
                }));
//#else
        //$$ modEventBus.addListener(RegisterClientReloadListenersEvent.class, event -> event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> RELOAD_CALLBACKS.forEach(callback -> callback.accept(resourceManager))));
//#endif

        modEventBus.addListener(RegisterGuiLayersEvent.class, event -> {
            for (BiConsumer<GuiGraphicsExtractor, DeltaTracker> overlay : OVERLAYS) {
//#if MC >= 26.3
                event.registerAboveAll(ChaosLib.id("debug_overlay"), overlay::accept);
//#else
                //$$ event.registerAbove(VanillaGuiLayers.DEBUG_OVERLAY, ChaosLib.id("debug_overlay"), overlay::accept);
//#endif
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
    public void registerDebugOverlay(BiConsumer<GuiGraphicsExtractor, DeltaTracker> renderer) {
        OVERLAYS.add(renderer);
    }
}

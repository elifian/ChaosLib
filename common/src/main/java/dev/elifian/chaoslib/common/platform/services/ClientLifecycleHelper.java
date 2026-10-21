package dev.elifian.chaoslib.common.platform.services;

import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
//#if MC >= 1.21.1
//$$ import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public interface ClientLifecycleHelper {
    void onRegisterShaders(Consumer<ChaosShaderRegistry> callback);

    void onClientResourceReload(Consumer<ResourceManager> callback);

//#if MC >= 1.21.1
    //$$ void registerDebugOverlay(BiConsumer<GuiGraphics, DeltaTracker> renderer);
//#else
    void registerDebugOverlay(BiConsumer<GuiGraphics, Float> renderer);
//#endif
}

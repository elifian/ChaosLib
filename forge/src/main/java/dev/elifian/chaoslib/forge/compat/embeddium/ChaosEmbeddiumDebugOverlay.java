package dev.elifian.chaoslib.forge.compat.embeddium;

import dev.elifian.chaoslib.forge.compat.chloride.ChlorideCompat;
import dev.elifian.chaoslib.common.compat.sodium.ChaosGpuSkinningDebugLog;
import dev.elifian.chaoslib.forge.mixin.compat.embeddium.ConsoleActiveMessageAccessor;
import dev.elifian.chaoslib.forge.mixin.compat.embeddium.ConsoleRendererAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import me.jellysquid.mods.sodium.client.gui.console.ConsoleRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.List;

@ClientOnly
public final class ChaosEmbeddiumDebugOverlay {
    private static Boolean embeddiumLoaded;

    private ChaosEmbeddiumDebugOverlay() {
    }

    public static void install() {
        ChaosGpuSkinningDebugLog.setTopOffsetProvider(ChaosEmbeddiumDebugOverlay::resolveHudOffset);
    }

    public static int resolveTopLeftReservedOffset() {
        return ChaosGpuSkinningDebugLog.resolveTopLeftReservedOffset(0.0f);
    }

    private static int resolveHudOffset() {
        Minecraft client = Minecraft.getInstance();
        return resolveConsoleOffset(client) + ChlorideCompat.resolveTopLeftFpsHudOffset(client);
    }

    private static boolean isEmbeddiumLoaded() {
        Boolean cached = embeddiumLoaded;
        if (cached != null) {
            return cached;
        }

        boolean loaded = Services.PLATFORM.isModLoaded("embeddium");
        embeddiumLoaded = loaded;
        return loaded;
    }

    private static int resolveConsoleOffset(Minecraft client) {
        if (!isEmbeddiumLoaded()) {
            return 0;
        }

        ConsoleRenderer renderer = ConsoleRendererAccessor.getInstance();
        if (renderer == null) {
            return 0;
        }

        List<?> activeMessages = ((ConsoleRendererAccessor) renderer).getActiveMessages();
        if (activeMessages == null || activeMessages.isEmpty()) {
            return 0;
        }

        int y = 4;
        for (Object message : activeMessages) {
            Component text = ((ConsoleActiveMessageAccessor) message).getText();
            List<?> wrapped = client.font.getSplitter().splitLines(text, 250, Style.EMPTY);
            y += Math.max(1, wrapped.size()) * 9 + 2;
        }

        return y;
    }
}

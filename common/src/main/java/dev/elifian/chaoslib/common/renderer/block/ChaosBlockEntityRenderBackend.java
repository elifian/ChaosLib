package dev.elifian.chaoslib.common.renderer.block;

import net.minecraft.network.chat.Component;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public enum ChaosBlockEntityRenderBackend {
    CHAOS_EARLY("chaos_early"),
    CHAOS("chaos"),
    MINECRAFT("minecraft"),
    CULLED("culled"),
    UNKNOWN("unknown");

    private final String translationSuffix;

    ChaosBlockEntityRenderBackend(String translationSuffix) {
        this.translationSuffix = translationSuffix;
    }

    public Component displayText() {
        return Component.translatable("chaoslib.sodium.debug.render_backend." + this.translationSuffix);
    }
}

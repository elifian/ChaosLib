package dev.elifian.chaoslib.renderer.block;

import net.minecraft.text.Text;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public enum ChaosBlockEntityRenderBackend {
    CHAOS_EARLY("chaos_early"),
    CHAOS("chaos"),
    MINECRAFT("minecraft"),
    STATIC_ONLY("static_only"),
    CULLED("culled"),
    UNKNOWN("unknown");

    private final String translationSuffix;

    ChaosBlockEntityRenderBackend(String translationSuffix) {
        this.translationSuffix = translationSuffix;
    }

    public Text displayText() {
        return Text.translatable("chaoslib.embeddium.debug.render_backend." + this.translationSuffix);
    }
}

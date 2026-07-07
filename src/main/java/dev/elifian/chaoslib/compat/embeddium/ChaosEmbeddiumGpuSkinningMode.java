package dev.elifian.chaoslib.compat.embeddium;

import net.minecraft.text.Text;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public enum ChaosEmbeddiumGpuSkinningMode {
    AUTO("auto"),
    FORCE_GPU("force_gpu"),
    FORCE_CPU("force_cpu");

    private final String translationSuffix;

    ChaosEmbeddiumGpuSkinningMode(String translationSuffix) {
        this.translationSuffix = translationSuffix;
    }

    public Text displayText() {
        return Text.translatable("chaoslib.embeddium.option.skinning_mode.value." + this.translationSuffix);
    }
}

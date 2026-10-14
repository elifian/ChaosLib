package dev.elifian.chaoslib.common.config;

import com.google.gson.annotations.SerializedName;
import net.minecraft.network.chat.Component;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public enum ChaosGraphicsApi {
    @SerializedName("opengl")
    OPENGL("opengl"),
    @SerializedName("vulkan")
    VULKAN("vulkan");

    private final String translationSuffix;

    ChaosGraphicsApi(String translationSuffix) {
        this.translationSuffix = translationSuffix;
    }

    public Component displayText() {
        return Component.translatable("chaoslib.config.option.graphics_api.value." + this.translationSuffix);
    }
}

package dev.elifian.chaoslib.loading.json.raw;

import com.google.gson.JsonObject;
import net.minecraft.util.JsonHelper;

public record ModelProperties(int textureWidth, int textureHeight, boolean gpuPipeline) {
    public static ModelProperties fromJson(JsonObject json) {
        return new ModelProperties(
                JsonHelper.getInt(json, "texture_width"),
                JsonHelper.getInt(json, "texture_height"),
                JsonHelper.getBoolean(json, "gpu_pipeline", true)
        );
    }
}

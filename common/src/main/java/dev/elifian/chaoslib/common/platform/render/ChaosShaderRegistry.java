package dev.elifian.chaoslib.common.platform.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

public interface ChaosShaderRegistry {
    void register(ResourceLocation id, VertexFormat vertexFormat, Consumer<ShaderInstance> onLoaded);
}

package dev.elifian.chaoslib.common.platform.render;


import java.util.function.Consumer;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
//#else
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
//#endif

public interface ChaosShaderRegistry {
//#if MC >= 26.3
    //$$ void register(ChaosGpuPipelineDescriptor descriptor, Consumer<ChaosGpuPipeline> onLoaded);
//#else
    void register(ResourceLocation id, VertexFormat vertexFormat, Consumer<ShaderInstance> onLoaded);
//#endif
}

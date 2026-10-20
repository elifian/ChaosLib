//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VulkanRenderPass.class)
public interface VulkanRenderPassAccessor {
    @Accessor("pipeline")
    VulkanRenderPipeline getPipeline();

    @Accessor("hasDepth")
    boolean getHasDepth();

    @Accessor("outputWidth")
    int getOutputWidth();

    @Accessor("outputHeight")
    int getOutputHeight();

    @Accessor("anyDescriptorDirty")
    void setAnyDescriptorDirty(boolean dirty);
}

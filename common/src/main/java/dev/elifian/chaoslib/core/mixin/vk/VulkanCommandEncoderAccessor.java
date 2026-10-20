//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(VulkanCommandEncoder.class)
public interface VulkanCommandEncoderAccessor {
    @Invoker("commandBuffer")
    VkCommandBuffer invokeCommandBuffer();

    @Invoker("objectInitCommandBuffer")
    VkCommandBuffer invokeObjectInitCommandBuffer();

    @Accessor("currentRenderPass")
    VulkanRenderPass getCurrentRenderPass();

    @Accessor("currentSubmitIndex")
    long getCurrentSubmitIndex();

    @Accessor("submitSemaphore")
    long getSubmitSemaphore();
}

//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin.vk;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.vk.host.ChaosVkHostPass;
import java.nio.ByteBuffer;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanRenderPass.class)
public abstract class VulkanRenderPassMixin {
    @Inject(method = "commandBuffer", at = @At("HEAD"))
    private void chaos$resumeHostPass(CallbackInfoReturnable<VkCommandBuffer> cir) {
        ChaosVkHostPass.resumeIfPending();
    }

    @Inject(method = "setVertexBuffer", at = @At("HEAD"))
    private void chaos$trackVertexBuffer(int slot, GpuBufferSlice vertexBuffer, CallbackInfo ci) {
        ChaosVkHostPass.vertexBuffer(slot, vertexBuffer);
    }

    @Inject(method = "setIndexBuffer", at = @At("HEAD"))
    private void chaos$trackIndexBuffer(GpuBuffer indexBuffer, IndexType indexType, CallbackInfo ci) {
        ChaosVkHostPass.indexBuffer(indexBuffer, indexType);
    }

    @Inject(method = "enableScissor", at = @At("HEAD"))
    private void chaos$trackScissor(int x, int y, int width, int height, CallbackInfo ci) {
        ChaosVkHostPass.scissor(x, y, width, height);
    }

    @Inject(method = "pushConstants", at = @At("HEAD"))
    private void chaos$trackConstants(ByteBuffer value, CallbackInfo ci) {
        ChaosVkHostPass.constants(value);
    }
}

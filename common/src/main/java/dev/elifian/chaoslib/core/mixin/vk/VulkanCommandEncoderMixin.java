//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin.vk;

import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.vk.host.ChaosVkHostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanCommandEncoder.class)
public abstract class VulkanCommandEncoderMixin {
    @Inject(method = "createRenderPass", at = @At("RETURN"))
    private void chaos$beginHostPass(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPassBackend> cir) {
        ChaosVkHostPass.begin(descriptor, (VulkanRenderPass) cir.getReturnValue());
    }

    @Inject(method = "submitRenderPass", at = @At("HEAD"))
    private void chaos$endHostPass(CallbackInfo ci) {
        ChaosVkHostPass.end();
    }
}

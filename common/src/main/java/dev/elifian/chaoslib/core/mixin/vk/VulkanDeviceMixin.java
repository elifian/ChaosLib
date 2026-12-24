//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanDevice.class)
public abstract class VulkanDeviceMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void chaos$releaseObjects(CallbackInfo ci) {
        ChaosGpu.closeDevice();
        ChaosVkDevice.destroyPipelineCache(((VulkanDevice) (Object) this).vkDevice());
    }
}

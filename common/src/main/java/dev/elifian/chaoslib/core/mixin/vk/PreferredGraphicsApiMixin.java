//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.api.device.GpuBackend;
import net.minecraft.client.PreferredGraphicsApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PreferredGraphicsApi.class)
public abstract class PreferredGraphicsApiMixin {
    @ModifyReturnValue(method = "getBackendsToTry", at = @At("RETURN"))
    private GpuBackend[] chaos$tryVulkanFirst(GpuBackend[] backends) {
        if ((Object) this != PreferredGraphicsApi.DEFAULT) return backends;
        return new GpuBackend[] {backends[1], backends[0]};
    }
}

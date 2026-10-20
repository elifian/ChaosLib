//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin.vk;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.PreferredGraphicsApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MinecraftBackendMixin {
    @WrapWithCondition(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;set(Ljava/lang/Object;)V"))
    private boolean chaos$keepVulkanAfterUncleanStart(OptionInstance<?> option, Object value) {
        return value != PreferredGraphicsApi.OPENGL;
    }
}

//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.world;

import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderInstance.class)
abstract class ShaderInstanceColorVolumeMixin {
    @Inject(method = "apply", at = @At("HEAD"))
    private void chaosLib$bindColorVolume(CallbackInfo ci) {
        ChaosGpuWorldLightVolumeStorage.bindColorVolume((ShaderInstance) (Object) this);
    }
}

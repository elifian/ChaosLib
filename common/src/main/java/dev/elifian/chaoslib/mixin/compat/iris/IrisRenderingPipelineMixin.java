package dev.elifian.chaoslib.mixin.compat.iris;

import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = IrisRenderingPipeline.class, remap = false)
//#if MC >= 1.21.1
public abstract class IrisRenderingPipelineMixin {
//#else
//$$ public abstract class IrisRenderingPipelineMixin { // shared Iris/Oculus hook
//#endif
    @Inject(method = "beginTranslucents()V", at = @At("RETURN"))
    private void flushQueuedTranslucents(CallbackInfo ci) {
        ChaosGpuWorldRenderDispatcher.flushShaderPackTranslucent();
        IrisCompatInternal.warmEngineShaders();
    }
}

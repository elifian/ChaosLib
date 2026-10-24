//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.compat.iris;

import dev.elifian.chaoslib.common.compat.iris.hook.IrisRenderingPipelineHooks;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = IrisRenderingPipeline.class, remap = false)
//#if MC >= 1.21.1
//$$ @Deprecated
//$$ public abstract class IrisRenderingPipelineMixin {
//#else
public abstract class IrisRenderingPipelineMixin {
//#endif
    @Inject(method = "beginTranslucents()V", at = @At("RETURN"))
    private void flushQueuedTranslucents(CallbackInfo ci) {
        IrisRenderingPipelineHooks.flushQueuedTranslucents();
    }
}

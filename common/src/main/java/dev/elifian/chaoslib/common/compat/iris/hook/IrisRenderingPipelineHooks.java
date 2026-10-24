//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.iris.hook;

import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@Deprecated
@ClientOnly
public final class IrisRenderingPipelineHooks {
    private IrisRenderingPipelineHooks() {
    }

    public static void flushQueuedTranslucents() {
        ChaosGpuWorldRenderDispatcher.flushShaderPackTranslucent();
        IrisCompatInternal.warmEngineShaders();
    }
}

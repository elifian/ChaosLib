package dev.elifian.chaoslib.compat.iris.hook;

import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.platform.ClientOnly;

/** Entry points used by the Iris/Oculus pipeline mixin, so every injection stays a single call. */
@ClientOnly
public final class IrisRenderingPipelineHooks {
    private IrisRenderingPipelineHooks() {
    }

    public static void flushQueuedTranslucents() {
        ChaosGpuWorldRenderDispatcher.flushShaderPackTranslucent();
        IrisCompatInternal.warmEngineShaders();
    }
}

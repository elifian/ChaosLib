package dev.elifian.chaoslib.compat.iris.hook;

import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.platform.ClientOnly;

/** Entry points used by the Iris/Oculus shadow renderer mixin, so every injection stays a single call. */
@ClientOnly
public final class ShadowRendererHooks {
    private ShadowRendererHooks() {
    }

    public static void flushQueuedShadowSolid() {
        ChaosGpuWorldRenderDispatcher.flushShaderPackShadowSolid();
    }

    public static void flushQueuedShadowTranslucents() {
        ChaosGpuWorldRenderDispatcher.flushShaderPackShadowTranslucent();
    }
}

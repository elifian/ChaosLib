//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.iris.hook;

import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@Deprecated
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

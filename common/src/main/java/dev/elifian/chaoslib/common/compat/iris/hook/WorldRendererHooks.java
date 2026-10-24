//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.iris.hook;

import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.gpu.render.ChaosShaderRenderPhase;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@Deprecated
@ClientOnly
public final class WorldRendererHooks {
    private WorldRendererHooks() {
    }

    public static void flushQueuedBlockEntitySolid() {
        ChaosGpuWorldRenderDispatcher.flushShaderPackMain(ChaosShaderRenderPhase.BLOCK_ENTITIES);
    }
}

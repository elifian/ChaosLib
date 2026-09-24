package dev.elifian.chaoslib.compat.iris.hook;

import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.gpu.render.ChaosShaderRenderPhase;
import dev.elifian.chaoslib.platform.ClientOnly;

@ClientOnly
public final class WorldRendererHooks {
    private WorldRendererHooks() {
    }

    public static void flushQueuedBlockEntitySolid() {
        ChaosGpuWorldRenderDispatcher.flushShaderPackMain(ChaosShaderRenderPhase.BLOCK_ENTITIES);
    }
}

package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;

@ClientOnly
public final class WorldRendererHooks {
    private WorldRendererHooks() {
    }

    public static void beginRenderFrame() {
        ChaosGpuWorldRenderDispatcher.beginWorldRender();
        ChaosBlockEntityRenderFrameClock.beginFrame();
        ChaosEngineConfig.beginFrame();
    }

    public static void endRenderFrame() {
        ChaosGpuWorldRenderDispatcher.endWorldRender();
    }
}

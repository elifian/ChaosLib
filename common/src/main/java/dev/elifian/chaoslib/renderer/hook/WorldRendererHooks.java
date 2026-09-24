package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderFrameClock;

@ClientOnly
public final class WorldRendererHooks {
    private WorldRendererHooks() {
    }

    public static void beginRenderFrame() {
        ChaosGpuWorldRenderDispatcher.beginWorldRender();
        ChaosBlockEntityRenderFrameClock.beginFrame();
    }

    public static void endRenderFrame() {
        ChaosGpuWorldRenderDispatcher.endWorldRender();
    }
}

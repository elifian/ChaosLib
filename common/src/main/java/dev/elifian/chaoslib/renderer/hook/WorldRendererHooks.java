package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderFrameClock;

/** Entry points used by the level renderer mixin, so every injection stays a single call. */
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

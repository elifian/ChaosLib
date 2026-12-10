package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.api.render.ChaosRetainedBackend;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public enum ChaosRenderStrategy {
    GPU_DRIVEN,
    PORTABLE;

    public static ChaosRenderStrategy select(ChaosRetainedBackend preferred, boolean multiDrawIndirect) {
        return preferred == ChaosRetainedBackend.AUTO && multiDrawIndirect ? GPU_DRIVEN : PORTABLE;
    }

    /** Render thread only: reads the GL capabilities of the current context. */
    public static ChaosRenderStrategy select() {
        return select(ChaosRetainedBackend.preferred(), supportsMultiDrawIndirect(ChaosGpu.executor()));
    }

    public static boolean supportsMultiDrawIndirect(ChaosGpuExecutor executor) {
        return executor.supports(ChaosGpuFeature.MULTI_DRAW_INDIRECT);
    }
}

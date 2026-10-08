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

    public static ChaosRenderStrategy select(ChaosRetainedBackend preferred, ChaosGpuExecutor executor) {
        if (preferred != ChaosRetainedBackend.AUTO) {
            return PORTABLE;
        }
        try {
            return executor.supports(ChaosGpuFeature.MULTI_DRAW_INDIRECT) ? GPU_DRIVEN : PORTABLE;
        } catch (IllegalStateException exception) {
            return PORTABLE;
        }
    }

    public static ChaosRenderStrategy select() {
        return select(ChaosRetainedBackend.preferred(), ChaosGpu.executor());
    }
}

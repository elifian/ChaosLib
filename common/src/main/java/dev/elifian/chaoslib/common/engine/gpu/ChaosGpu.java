package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlExecutor;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosGpu {
    private static ChaosGpuExecutor executor = ChaosGpuDebugExecutor.wrapIfEnabled(new ChaosGlExecutor());

    private ChaosGpu() {
    }

    public static ChaosGpuExecutor executor() {
        return executor;
    }

    public static void install(ChaosGpuExecutor replacement) {
        executor.flushDeletions();
        executor = ChaosGpuDebugExecutor.wrapIfEnabled(replacement);
    }
}

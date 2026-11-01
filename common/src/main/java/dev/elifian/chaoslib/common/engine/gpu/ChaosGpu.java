package dev.elifian.chaoslib.common.engine.gpu;


import dev.elifian.chaoslib.common.platform.ClientOnly;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkExecutor;
//#else
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlExecutor;
//#endif

@ClientOnly
public final class ChaosGpu {
//#if MC >= 26.3
    //$$ private static ChaosGpuExecutor executor = ChaosGpuDebugExecutor.wrapIfEnabled(new ChaosVkExecutor());
//#else
    private static ChaosGpuExecutor executor = ChaosGpuDebugExecutor.wrapIfEnabled(new ChaosGlExecutor());
//#endif
    private static boolean isFrameEnded;

    private ChaosGpu() {
    }

    public static ChaosGpuExecutor executor() {
        return executor;
    }

    public static void install(ChaosGpuExecutor replacement) {
        executor.flushDeletions();
        executor = ChaosGpuDebugExecutor.wrapIfEnabled(replacement);
    }

    public static void endFrame() {
        executor.endFrame();
        isFrameEnded = true;
    }

    public static void onSwap() {
        if (!isFrameEnded) executor.endFrame();
        isFrameEnded = false;
    }
}

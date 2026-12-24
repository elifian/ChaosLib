package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.List;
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
    private static final List<Runnable> DEVICE_RELEASES = new ArrayList<>();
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

    /**
     * Registers the release of GPU objects kept for the whole session. Releases run once on the render thread as the
     * device closes, while it can still destroy objects; render thread only.
     */
    public static void onDeviceClose(Runnable release) {
        DEVICE_RELEASES.add(release);
    }

    /** Called by the backend as its device starts closing. */
    public static void closeDevice() {
        DEVICE_RELEASES.forEach(Runnable::run);
        DEVICE_RELEASES.clear();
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

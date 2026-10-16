package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlExecutor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ClientOnly
public final class ChaosVkBackend {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");

    private static ChaosVkExecutor installed;

    private ChaosVkBackend() {
    }

    public static void select(boolean isVulkan) {
        if (isVulkan == (installed != null)) {
            return;
        }
        if (installed != null) {
            ChaosVkExecutor vulkan = installed;
            installed = null;
            ChaosGpu.install(vulkan.gl);
            vulkan.close();
            LOGGER.info("[ChaosLib Vulkan] compute is back on OpenGL");
            return;
        }
        if (ChaosGpu.executor().unwrap() instanceof ChaosGlExecutor gl) {
            installed = new ChaosVkExecutor(gl);
            ChaosGpu.install(installed);
            LOGGER.info("[ChaosLib Vulkan] selected; the device opens with the first async compute pass");
        }
    }

    public static String describe() {
        ChaosVkExecutor vulkan = installed;
        if (vulkan == null) {
            return "ChaosLib GPU: OpenGL";
        }
        if (!vulkan.isOpen()) {
            return "ChaosLib GPU: Vulkan (idle)";
        }
        return vulkan.usesAsyncQueue() ? "ChaosLib GPU: Vulkan (async)" : "ChaosLib GPU: Vulkan";
    }

    public static ChaosVkExecutor active() {
        return installed;
    }
}

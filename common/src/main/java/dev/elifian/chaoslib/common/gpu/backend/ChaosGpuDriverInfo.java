package dev.elifian.chaoslib.common.gpu.backend;


import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.regex.Pattern;

@ClientOnly
public final class ChaosGpuDriverInfo {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChaosGpuDriverInfo.class);
    private static Boolean amdAtiRadeon;

    private ChaosGpuDriverInfo() {
    }

    public static boolean isAmdAtiRadeon() {
        Boolean cached = amdAtiRadeon;
        if (cached != null) {
            return cached;
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        String vendor = gpu.vendor();
        String renderer = gpu.renderer();
        String version = gpu.version();
        boolean detected = containsAnyWord(vendor, "amd", "ati")
                || containsAnyWord(renderer, "amd", "ati", "radeon")
                || containsAnyWord(version, "amd", "ati");
        amdAtiRadeon = detected;
        return detected;
    }

    private static boolean containsAnyWord(String value, String... needles) {
        String lower = value.toLowerCase(Locale.ROOT);
        for (String needle : needles) {
            if (Pattern.compile("\\b" + Pattern.quote(needle) + "\\b").matcher(lower).find()) return true;
        }
        return false;
    }
}

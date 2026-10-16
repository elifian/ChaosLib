package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.core.config.ChaosJson5Config;

public final class ChaosLibCommonConfig {
    private static final ChaosJson5Config<ChaosLibCommonOptions> FILE = new ChaosJson5Config<>(
            Services.PLATFORM.configDirectory().resolve("chaoslib"), "chaoslib-common",
            "ChaosLib settings shared by client and server.", ChaosLibCommonOptions.class, ChaosLibCommonOptions::new);
    private static ChaosLibCommonOptions options = new ChaosLibCommonOptions();
    private static boolean loaded;

    private ChaosLibCommonConfig() {
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        options = FILE.load();
        FILE.save(options);
    }

    public static boolean examplesEnabled() {
        load();
        return options.enableExamples;
    }
}

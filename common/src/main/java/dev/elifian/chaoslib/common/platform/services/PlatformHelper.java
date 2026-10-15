package dev.elifian.chaoslib.common.platform.services;

import java.nio.file.Path;

public interface PlatformHelper {
    String platformName();

    boolean isModLoaded(String modId);

    boolean isClient();

    boolean isDevelopmentEnvironment();

    Path configDirectory();

    String modVersion(String modId);

    String modName(String modId);
}

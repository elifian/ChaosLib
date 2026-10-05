package dev.elifian.chaoslib.common.platform.services;

import java.nio.file.Path;
import java.util.List;

public interface ModelDiscoveryHelper {
    List<String> knownGeoModelClassNames();

    List<Path> classScanRoots();
}

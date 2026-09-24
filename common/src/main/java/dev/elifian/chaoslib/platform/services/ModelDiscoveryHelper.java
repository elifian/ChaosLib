package dev.elifian.chaoslib.platform.services;

import java.nio.file.Path;
import java.util.List;

public interface ModelDiscoveryHelper {
    List<String> knownGeoModelClassNames();

    List<Path> classScanRoots();
}

package dev.elifian.chaoslib.platform.services;

import java.util.List;

/**
 * Finds GeoModel subclasses across the loaded mods. NeoForge answers from the loader's
 * scan data; Fabric has no equivalent and answers from its own index.
 */
public interface ModelDiscoveryHelper {
    /**
     * Returns the binary names of every class that directly extends {@code GeoModel}.
     */
    List<String> findGeoModelClassNames();
}

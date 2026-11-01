package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Source of steering commands for a {@link GeoWalkerEntity}. Supply one from
 * {@link GeoWalkerEntity#getWalkerController()} instead of driving {@link GeoWalkerEntity#steer} by hand; the library
 * ships controllers that follow a vanilla path or crawl surfaces.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public interface GeoWalkerController {
    /** Called on the server every tick before the walker moves. */
    void steer(GeoWalkerSteering steering);
}

package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Draws over the finished frame of the shader pack, once per frame right after its final pass, with the main target
 * bound and holding the frame's colors.
 */
@FunctionalInterface
@ChaosApi.Since("2.2.0")
public interface ChaosSecondaryRegionOverlay {
    void draw();
}

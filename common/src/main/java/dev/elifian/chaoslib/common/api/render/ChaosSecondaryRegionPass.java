package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Draws secondary worlds inside the running pack frame, after the opaque geometry of the main world and before
 * lighting. The pass brackets each nested world render with ChaosShaderPackRendering.enterSecondaryRegion and
 * exitSecondaryRegion.
 */
@FunctionalInterface
@ChaosApi.Since("2.2.0")
public interface ChaosSecondaryRegionPass {
    void render(float partialTick);
}

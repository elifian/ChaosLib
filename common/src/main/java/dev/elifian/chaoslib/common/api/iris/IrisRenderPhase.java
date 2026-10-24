//#file-if MC < 26.3
package dev.elifian.chaoslib.common.api.iris;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Iris pipeline phase used while custom geometry is submitted.
 *
 * @deprecated Iris support is no longer developed; ChaosLib only supports Avel from now on.
 */
@Deprecated
@ChaosApi.Since("2.2.0")
public enum IrisRenderPhase {
    /** No entity-specific pipeline state. Intended for generic or already-managed draws. */
    NONE,

    /** Entity and item geometry, including custom entity models and dropped-item renderers. */
    ENTITIES,

    /** Block-entity geometry rendered outside the vanilla block-entity buffer path. */
    BLOCK_ENTITIES,

    OUTLINE
}

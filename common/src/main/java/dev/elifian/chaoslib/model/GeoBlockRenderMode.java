package dev.elifian.chaoslib.model;

/**
 * Selects how a ChaosLib block entity participates in block rendering.
 */
public enum GeoBlockRenderMode {
    /**
     * Default ChaosLib behavior: static chunk model when possible, BER for live pose/additions.
     */
    AUTO,

    /** Fully static block path. */
    STATIC_ONLY
}

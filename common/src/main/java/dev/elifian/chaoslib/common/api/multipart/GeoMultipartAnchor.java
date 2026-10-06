package dev.elifian.chaoslib.common.api.multipart;

/**
 * Selects which local point of a tracked bone is used as the hitbox anchor.
 */
public enum GeoMultipartAnchor {
    /**
     * Uses the bone pivot as the local hitbox center.
     */
    PIVOT,
    BONE_BOUNDS_CENTER
}

package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Declares the hitboxes of a {@link GeoMultipartEntity}, each bound to a tracked bone. Without explicit sizes the box
 * encloses the bone's cubes. Sizes are on the bone's local axes, the anchor is the local point the box is centred on
 * before offsets apply, and overloads without a depth use the width for it.
 */
@ChaosApi.Since("2.2.0")
public interface GeoMultipartPartRegistrar {
    /** Part object with its own logic. */
    <P extends GeoEntityPart<?>> P trackPart(P part);

    default void track(String trackedBoneName) {
        this.track(trackedBoneName, GeoMultipartAnchor.BONE_BOUNDS_CENTER);
    }

    default void track(String trackedBoneName, GeoMultipartAnchor anchor) {
        this.track(trackedBoneName, anchor, GeoMultipartOffset.ZERO);
    }

    void track(String trackedBoneName, GeoMultipartAnchor anchor, GeoMultipartOffset offset);

    /** Hitbox that keeps the relief of the bone's cubes instead of one enclosing box. */
    default void trackDetailed(String trackedBoneName) {
        this.trackDetailed(trackedBoneName, GeoMultipartOffset.ZERO);
    }

    void trackDetailed(String trackedBoneName, GeoMultipartOffset offset);

    default void track(String trackedBoneName, float width, float height) {
        this.track(trackedBoneName, GeoMultipartAnchor.PIVOT, width, height, width, 0.0f, 0.0f, 0.0f);
    }

    default void track(String trackedBoneName, float width, float height, float depth) {
        this.track(trackedBoneName, GeoMultipartAnchor.PIVOT, width, height, depth, 0.0f, 0.0f, 0.0f);
    }

    default void track(String trackedBoneName, float width, float height, float offsetX, float offsetY, float offsetZ) {
        this.track(trackedBoneName, GeoMultipartAnchor.PIVOT, width, height, width, offsetX, offsetY, offsetZ);
    }

    default void track(
            String trackedBoneName,
            float width,
            float height,
            float depth,
            float offsetX,
            float offsetY,
            float offsetZ
    ) {
        this.track(trackedBoneName, GeoMultipartAnchor.PIVOT, width, height, depth, offsetX, offsetY, offsetZ);
    }

    default void track(String trackedBoneName, GeoMultipartAnchor anchor, float width, float height) {
        this.track(trackedBoneName, anchor, width, height, width, 0.0f, 0.0f, 0.0f);
    }

    default void track(String trackedBoneName, GeoMultipartAnchor anchor, float width, float height, float depth) {
        this.track(trackedBoneName, anchor, width, height, depth, 0.0f, 0.0f, 0.0f);
    }

    default void track(
            String trackedBoneName,
            GeoMultipartAnchor anchor,
            float width,
            float height,
            float offsetX,
            float offsetY,
            float offsetZ
    ) {
        this.track(trackedBoneName, anchor, width, height, width, offsetX, offsetY, offsetZ);
    }

    void track(
            String trackedBoneName,
            GeoMultipartAnchor anchor,
            float width,
            float height,
            float depth,
            float offsetX,
            float offsetY,
            float offsetZ
    );
}

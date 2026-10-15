package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Local point of a tracked bone the hitbox is centred on. */
@ChaosApi.Since("2.2.0")
public enum GeoMultipartAnchor {
    /** Bone pivot. */
    PIVOT,
    BONE_BOUNDS_CENTER
}

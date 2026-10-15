package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Local voxel bounds of a tracked bone. */
@ChaosApi.Since("2.2.0")
public record GeoMultipartBoneBounds(
        float width,
        float height,
        float depth,
        float centerX,
        float centerY,
        float centerZ,
        float qx,
        float qy,
        float qz,
        float qw
) {
}

package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Local hitbox offset in blocks. */
@ChaosApi.Since("2.2.0")
public record GeoMultipartOffset(float x, float y, float z) {
    public static final GeoMultipartOffset ZERO = new GeoMultipartOffset(0.0f, 0.0f, 0.0f);
}

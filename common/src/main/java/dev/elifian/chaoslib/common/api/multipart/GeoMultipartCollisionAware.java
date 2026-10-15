package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Lets an entity that owns no parts decide how it interacts with other entities' parts. */
@ChaosApi.Since("2.2.0")
public interface GeoMultipartCollisionAware {
    default boolean canInteractWithMultipart(GeoMultipartInteractionType type, GeoEntityPart<?> part) {
        return true;
    }
}

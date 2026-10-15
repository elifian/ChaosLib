package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.entity.Entity;

/** Global veto on multipart hitbox queries, registered through {@link GeoMultipartRules}. */
@FunctionalInterface
@ChaosApi.Since("2.2.0")
public interface GeoMultipartRule {
    /** @param other entity on the other side of the query, null when there is none */
    boolean allows(GeoMultipartInteractionType type, GeoEntityPart<?> part, Entity other);
}

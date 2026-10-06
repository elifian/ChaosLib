package dev.elifian.chaoslib.common.api.multipart;

import net.minecraft.world.entity.Entity;

/**
 * Global veto hook for multipart hitbox queries, registered through {@link GeoMultipartRules}.
 */
@FunctionalInterface
public interface GeoMultipartRule {
    /**
     * Returns whether the given interaction with the given part is allowed.
     *
     * @param type interaction being resolved
     * @param part multipart hitbox being queried
     * @param other entity on the other side of the query, or {@code null} when there is none
     */
    boolean allows(GeoMultipartInteractionType type, GeoEntityPart<?> part, Entity other);
}

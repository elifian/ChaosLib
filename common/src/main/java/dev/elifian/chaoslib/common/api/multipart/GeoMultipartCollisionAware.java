package dev.elifian.chaoslib.common.api.multipart;

/**
 * Implemented by entities that are not multipart owners themselves but want a say in how they
 * interact with foreign multipart hitboxes.
 */
public interface GeoMultipartCollisionAware {
    /**
     * Returns whether this entity accepts the given interaction with the given multipart hitbox.
     */
    default boolean canInteractWithMultipart(GeoMultipartInteractionType type, GeoEntityPart<?> part) {
        return true;
    }
}

package dev.elifian.chaoslib.api.multipart;

/**
 * How a multipart hitbox reacts to an entity that overlaps it.
 */
public enum GeoMultipartPushBehaviour {
    /**
     * The hitbox never moves entities on its own. It still blocks movement and still supports entities
     * standing on it, so entities can walk and jump on parts without being shoved around.
     */
    NONE,
    /**
     * Vanilla entity behaviour: a horizontal impulse only, the way {@code Entity#push} separates two
     * entities. Positions are never edited directly.
     */
    VANILLA,
    /**
     * Vanilla's impulse plus a direct position correction along the shortest separating axis, the way
     * {@code Entity#moveTowardsClosestSpace} frees an entity a block appeared around. Use for hitboxes
     * that must never keep anything trapped inside.
     */
    PUSH_OUT
}

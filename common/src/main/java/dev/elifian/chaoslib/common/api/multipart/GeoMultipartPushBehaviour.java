package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** How a multipart hitbox reacts to an entity that overlaps it. */
@ChaosApi.Since("2.2.0")
public enum GeoMultipartPushBehaviour {
    /**
     * The hitbox never moves entities on its own. It still blocks movement and still supports entities
     * standing on it, so entities can walk and jump on parts without being shoved around.
     */
    NONE,
    /** Horizontal impulse only, like Entity.push between two entities; positions are never edited. */
    VANILLA,
    PUSH_OUT
}

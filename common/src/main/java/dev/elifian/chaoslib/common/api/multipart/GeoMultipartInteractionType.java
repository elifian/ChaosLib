package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Kind of query a multipart hitbox is being tested for. */
@ChaosApi.Since("2.2.0")
public enum GeoMultipartInteractionType {
    /** Movement blocking and space checks. */
    COLLISION,
    /** Standing on top of a part and sneak ledge protection. */
    SUPPORT,
    /** Crosshair picking and melee hit resolution. */
    TARGETING,
    /** Projectile hit resolution. */
    PROJECTILE,
    /** Damage forwarded from a part to the owner. */
    DAMAGE,
    INTERACTION
}

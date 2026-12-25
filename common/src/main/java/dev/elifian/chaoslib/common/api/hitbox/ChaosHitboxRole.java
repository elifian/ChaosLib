package dev.elifian.chaoslib.common.api.hitbox;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * What a {@link ChaosHitbox} answers for. A role that at least one part of an owner covers replaces the vanilla shape
 * of that owner for the role; a role no part covers keeps the vanilla behaviour:
 *
 * <table>
 * <tr><th>Role</th><th>Block, covered</th><th>Entity, covered</th><th>Not covered</th></tr>
 * <tr><td>COLLISION</td><td>collision shape becomes the oriented parts</td><td>parts block movement like a boat</td><td>vanilla collision</td></tr>
 * <tr><td>OUTLINE</td><td>selection shape and drawn outline become the parts</td><td>parts drawn in F3+B</td><td>vanilla outline</td></tr>
 * <tr><td>RAY</td><td>crosshair targets only the parts, use resolves the part</td><td>crosshair and melee target only the parts</td><td>vanilla shape or bounding box</td></tr>
 * <tr><td>PROJECTILE</td><td>projectiles stop only at the parts</td><td>projectiles hit only the parts</td><td>vanilla collision shape or bounding box</td></tr>
 * <tr><td>DAMAGE</td><td>-</td><td>damage from a hit on the part is multiplied by its factor</td><td>factor 1</td></tr>
 * </table>
 *
 * Damage without a part hit, such as fire or a mob's melee swing, keeps factor 1.
 */
@ChaosApi.Since("3.1.0")
public enum ChaosHitboxRole {
    COLLISION,
    OUTLINE,
    RAY,
    PROJECTILE,
    DAMAGE
}

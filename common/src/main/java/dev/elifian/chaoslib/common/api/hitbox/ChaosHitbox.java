package dev.elifian.chaoslib.common.api.hitbox;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One named oriented box of a block or entity, resolved to world space for the current moment.
 *
 * @param pose world centre and rotation of the box
 * @param width size along the box's local X axis, in blocks
 * @param height size along the box's local Y axis, in blocks
 * @param depth size along the box's local Z axis, in blocks
 * @param roles queries the part answers, see {@link ChaosHitboxRole} for the replacement rule
 * @param damageFactor multiplier of damage from a hit on the part, used with {@link ChaosHitboxRole#DAMAGE}
 */
@ChaosApi.Since("3.1.0")
public record ChaosHitbox(String name, GeoTrackedBonePose pose, double width, double height, double depth, Set<ChaosHitboxRole> roles, float damageFactor) {
    public ChaosHitbox {
        roles = Set.copyOf(roles);
    }

    public boolean has(ChaosHitboxRole role) {
        return this.roles.contains(role);
    }

    /** Axis-aligned box enclosing the oriented box. */
    public AABB enclosingBox() {
        return this.pose.computeEnclosingBox(this.width, this.height, this.depth);
    }

    /** First point where the segment enters the box. */
    public Optional<Vec3> raycast(Vec3 from, Vec3 to) {
        return GeoMultipartHitboxMath.raycast(this.pose, this.width, this.height, this.depth, from, to);
    }

    public boolean contains(Vec3 point) {
        return GeoMultipartHitboxMath.containsPoint(this.pose, this.width, this.height, this.depth, point);
    }
}

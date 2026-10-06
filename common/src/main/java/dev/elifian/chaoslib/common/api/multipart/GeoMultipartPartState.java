package dev.elifian.chaoslib.common.api.multipart;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Pose of a single multipart hitbox for the current tick, as physics and hit resolution see it.
 */
public interface GeoMultipartPartState {
    /**
     * Returns the hitbox this state belongs to.
     */
    GeoEntityPart<?> part();

    /**
     * Returns the pose for the current tick.
     */
    GeoTrackedBonePose pose();

    /**
     * Returns the pose at the end of the previous tick.
     */
    GeoTrackedBonePose previousPose();

    /**
     * Returns the axis-aligned bounds of the current pose.
     */
    AABB enclosingBox();

    /**
     * Tests broad-phase overlap directly, without allocating an inflated AABB.
     */
    default boolean enclosingBoxIntersects(AABB box, double margin) {
        AABB enclosing = this.enclosingBox();
        return enclosing.minX - margin < box.maxX
                && enclosing.maxX + margin > box.minX
                && enclosing.minY - margin < box.maxY
                && enclosing.maxY + margin > box.minY
                && enclosing.minZ - margin < box.maxZ
                && enclosing.maxZ + margin > box.minZ;
    }

    default double deltaX() {
        return this.pose().x() - this.previousPose().x();
    }

    default double deltaY() {
        return this.pose().y() - this.previousPose().y();
    }

    default double deltaZ() {
        return this.pose().z() - this.previousPose().z();
    }

    /**
     * Returns how far the hitbox travelled since the previous tick.
     */
    default Vec3 delta() {
        return new Vec3(this.deltaX(), this.deltaY(), this.deltaZ());
    }
}

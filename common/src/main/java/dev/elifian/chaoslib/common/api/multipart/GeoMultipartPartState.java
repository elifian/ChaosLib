package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pose of one part for the current tick, as physics and hit resolution see it. */
@ChaosApi.Since("2.2.0")
public interface GeoMultipartPartState {
    GeoEntityPart<?> part();

    GeoTrackedBonePose pose();

    GeoTrackedBonePose previousPose();

    AABB enclosingBox();

    /** Broad-phase test without allocating an inflated box. */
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

    default Vec3 delta() {
        return new Vec3(this.deltaX(), this.deltaY(), this.deltaZ());
    }
}

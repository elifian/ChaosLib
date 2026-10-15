package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Box built from a bone cube, stored relative to the tracked bone pose. */
@ChaosApi.Since("2.2.0")
public record GeoMultipartLocalBox(
        float width,
        float height,
        float depth,
        float centerX,
        float centerY,
        float centerZ,
        float qx,
        float qy,
        float qz,
        float qw
) {
    public GeoTrackedBonePose resolve(GeoTrackedBonePose pose) {
        GeoTrackedBonePose resolved = pose.withLocalOffset(this.centerX, this.centerY, this.centerZ);
        if (this.qx == 0.0f && this.qy == 0.0f && this.qz == 0.0f && this.qw == 1.0f) {
            return resolved;
        }
        return resolved.withLocalRotation(this.qx, this.qy, this.qz, this.qw);
    }

    public AABB computeEnclosingBox(GeoTrackedBonePose pose) {
        return this.resolve(pose).computeEnclosingBox(this.width, this.height, this.depth);
    }

    public Optional<Vec3> raycast(GeoTrackedBonePose pose, Vec3 from, Vec3 to) {
        GeoTrackedBonePose resolved = this.resolve(pose);
        return GeoMultipartHitboxMath.raycast(resolved, this.width, this.height, this.depth, from, to);
    }

    public boolean containsPoint(GeoTrackedBonePose pose, Vec3 point) {
        GeoTrackedBonePose resolved = this.resolve(pose);
        return GeoMultipartHitboxMath.containsPoint(resolved, this.width, this.height, this.depth, point);
    }

    public Optional<Vec3> sweepAabbAgainst(GeoTrackedBonePose pose, Vec3 from, Vec3 to, double halfExtentX,
            double halfExtentY, double halfExtentZ) {
        GeoTrackedBonePose resolved = this.resolve(pose);
        return GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(
                resolved,
                this.width,
                this.height,
                this.depth,
                from,
                to,
                halfExtentX,
                halfExtentY,
                halfExtentZ
        );
    }

    public Optional<GeoMultipartSweepResult> sweepAgainst(
            GeoTrackedBonePose pose,
            Vec3 center,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            Vec3 relativeMovement
    ) {
        GeoTrackedBonePose resolved = this.resolve(pose);
        return GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(
                resolved,
                this.width,
                this.height,
                this.depth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ,
                relativeMovement
        );
    }

    public Vec3 computePenetration(GeoTrackedBonePose pose, Vec3 center, double halfExtentX, double halfExtentY,
            double halfExtentZ) {
        GeoTrackedBonePose resolved = this.resolve(pose);
        return GeoMultipartHitboxMath.penetrationVector(
                resolved,
                this.width,
                this.height,
                this.depth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ
        );
    }

    public boolean intersectsAabb(GeoTrackedBonePose pose, Vec3 center, double halfExtentX, double halfExtentY,
            double halfExtentZ) {
        GeoTrackedBonePose resolved = this.resolve(pose);
        return GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(
                resolved,
                this.width,
                this.height,
                this.depth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ
        );
    }
}

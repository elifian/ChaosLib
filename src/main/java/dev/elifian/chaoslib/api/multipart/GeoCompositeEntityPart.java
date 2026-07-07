package dev.elifian.chaoslib.api.multipart;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Multipart part that resolves to multiple local cube hitboxes instead of a single oriented box.
 */
public class GeoCompositeEntityPart<T extends LivingEntity & GeoMultipartEntity> extends GeoEntityPart<T> {
    private final List<GeoMultipartLocalBox> localBoxes;

    public GeoCompositeEntityPart(
            T owner,
            String trackedBoneName,
            float width,
            float height,
            float depth,
            float offsetX,
            float offsetY,
            float offsetZ,
            float localRotationQx,
            float localRotationQy,
            float localRotationQz,
            float localRotationQw,
            List<GeoMultipartLocalBox> localBoxes
    ) {
        super(owner, trackedBoneName, width, height, depth, offsetX, offsetY, offsetZ, localRotationQx, localRotationQy, localRotationQz, localRotationQw);
        this.localBoxes = List.copyOf(localBoxes);
    }

    public List<GeoMultipartLocalBox> getLocalBoxes() {
        return this.localBoxes;
    }

    @Override
    public Box computeEnclosingBox(GeoTrackedBonePose pose) {
        Box union = null;
        for (GeoMultipartLocalBox localBox : this.localBoxes) {
            Box box = localBox.computeEnclosingBox(pose);
            union = union == null ? box : union.union(box);
        }
        return union != null ? union : super.computeEnclosingBox(pose);
    }

    @Override
    public Optional<Vec3d> raycast(GeoTrackedBonePose pose, Vec3d from, Vec3d to) {
        Optional<Vec3d> bestHit = Optional.empty();
        double bestDistanceSquared = Double.POSITIVE_INFINITY;
        for (GeoMultipartLocalBox localBox : this.localBoxes) {
            Optional<Vec3d> hit = localBox.raycast(pose, from, to);
            if (hit.isEmpty()) {
                continue;
            }
            double distanceSquared = from.squaredDistanceTo(hit.get());
            if (distanceSquared < bestDistanceSquared) {
                bestDistanceSquared = distanceSquared;
                bestHit = hit;
            }
        }
        return bestHit;
    }

    @Override
    public boolean containsPoint(GeoTrackedBonePose pose, Vec3d point) {
        for (GeoMultipartLocalBox localBox : this.localBoxes) {
            if (localBox.containsPoint(pose, point)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Optional<Vec3d> sweepAabbAgainst(GeoTrackedBonePose pose, Vec3d from, Vec3d to, double halfExtentX, double halfExtentY, double halfExtentZ) {
        Optional<Vec3d> bestHit = Optional.empty();
        double bestDistanceSquared = Double.POSITIVE_INFINITY;
        for (GeoMultipartLocalBox localBox : this.localBoxes) {
            Optional<Vec3d> hit = localBox.sweepAabbAgainst(pose, from, to, halfExtentX, halfExtentY, halfExtentZ);
            if (hit.isEmpty()) {
                continue;
            }
            double distanceSquared = from.squaredDistanceTo(hit.get());
            if (distanceSquared < bestDistanceSquared) {
                bestDistanceSquared = distanceSquared;
                bestHit = hit;
            }
        }
        return bestHit;
    }

    @Override
    public boolean intersectsAabb(GeoTrackedBonePose pose, Vec3d center, double halfExtentX, double halfExtentY, double halfExtentZ) {
        for (GeoMultipartLocalBox localBox : this.localBoxes) {
            if (localBox.intersectsAabb(pose, center, halfExtentX, halfExtentY, halfExtentZ)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void appendCollisionBoxes(GeoTrackedBonePose pose, Box filter, List<Box> target) {
        for (GeoMultipartLocalBox localBox : this.localBoxes) {
            Box box = localBox.computeEnclosingBox(pose);
            if (filter == null || box.intersects(filter)) {
                target.add(box);
            }
        }
    }

    @Override
    public void appendDebugBoxes(GeoTrackedBonePose pose, List<Vec3d[]> target) {
        for (GeoMultipartLocalBox localBox : this.localBoxes) {
            GeoTrackedBonePose resolvedPose = localBox.resolve(pose);
            target.add(GeoEntityPart.computeDebugCorners(resolvedPose, localBox.width(), localBox.height(), localBox.depth()));
        }
    }
}

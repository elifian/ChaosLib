package dev.elifian.chaoslib.client.multipart;

import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;

public final class GeoMultipartHitboxHelper {
    private GeoMultipartHitboxHelper() {
    }

    public static GeoTrackedBonePose resolvePartPose(GeoTrackedBonePose pose, GeoEntityPart<?> part) {
        return part.resolveTrackedPose(pose);
    }

    public static Box enclosingBox(GeoTrackedBonePose pose, GeoEntityPart<?> part) {
        return part.computeEnclosingBox(pose);
    }

    public static Optional<Vec3d> raycast(GeoTrackedBonePose pose, GeoEntityPart<?> part, Vec3d from, Vec3d to) {
        return part.raycast(pose, from, to);
    }

    public static boolean containsPoint(GeoTrackedBonePose pose, GeoEntityPart<?> part, Vec3d point) {
        return part.containsPoint(pose, point);
    }
}

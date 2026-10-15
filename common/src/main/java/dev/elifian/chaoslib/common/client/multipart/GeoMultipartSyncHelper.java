package dev.elifian.chaoslib.common.client.multipart;

import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoBoneTrackingHelper;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import net.minecraft.world.entity.Entity;

import dev.elifian.chaoslib.common.platform.ClientOnly;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

@ClientOnly
public final class GeoMultipartSyncHelper {
    private GeoMultipartSyncHelper() {
    }

    public static <T extends Entity & GeoMultipartEntity> void sync(T entity, Function<String,
            Optional<GeoBone>> boneResolver) {
        Set<String> trackedBones = entity.getTrackedBones();
        if (trackedBones.isEmpty()) {
            return;
        }

        Map<String, GeoTrackedBonePose> poses = GeoBoneTrackingHelper.collectWorldPoses(trackedBones, boneResolver);
        if (poses.isEmpty()) {
            return;
        }

        GeoMultipartClientPoseStore.updateVisual(entity, poses);
    }

    public static <T extends Entity & GeoMultipartEntity> void sync(T entity, Map<String, GeoTrackedBonePose> poses) {
        if (poses == null || poses.isEmpty()) {
            return;
        }

        GeoMultipartClientPoseStore.updateVisual(entity, poses);
    }
}

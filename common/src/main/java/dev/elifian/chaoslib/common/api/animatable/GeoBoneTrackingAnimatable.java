package dev.elifian.chaoslib.common.api.animatable;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Receives world transforms of tracked bones from the client. */
@ChaosApi.Since("2.2.0")
public interface GeoBoneTrackingAnimatable {
    Set<String> getTrackedBones();

    /** Reads tracked bone poses back from the GPU animation path. */
    default boolean requiresGpuBoneTrackingReadback() {
        return false;
    }

    /** Minimum ticks between GPU readbacks. */
    default int getGpuBoneTrackingReadbackIntervalTicks() {
        return 1;
    }

    /** Positions only, without rotation. */
    default void receiveTrackedBonePositions(Map<String, Vec3> positions) {
        if (positions == null || positions.isEmpty()) {
            this.receiveTrackedBonePoses(Map.of());
            return;
        }

        LinkedHashMap<String, GeoTrackedBonePose> poses = new LinkedHashMap<>();
        for (Map.Entry<String, Vec3> entry : positions.entrySet()) {
            poses.put(entry.getKey(), GeoTrackedBonePose.atPosition(entry.getValue()));
        }
        this.receiveTrackedBonePoses(Map.copyOf(poses));
    }

    /** Positions and rotations. */
    default void receiveTrackedBonePoses(Map<String, GeoTrackedBonePose> poses) {
        if (poses == null || poses.isEmpty()) {
            return;
        }

        LinkedHashMap<String, Vec3> positions = new LinkedHashMap<>();
        for (Map.Entry<String, GeoTrackedBonePose> entry : poses.entrySet()) {
            positions.put(entry.getKey(), entry.getValue().position());
        }
        this.receiveTrackedBonePositions(Map.copyOf(positions));
    }
}

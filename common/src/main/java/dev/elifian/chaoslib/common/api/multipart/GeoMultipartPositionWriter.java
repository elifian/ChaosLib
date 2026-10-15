package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartPartManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import java.util.Map;

/** Writes part poses for owners whose poses come from {@link GeoMultipartEntity#writeMultipartPositions}. */
@ChaosApi.Since("2.2.0")
public final class GeoMultipartPositionWriter<T extends Entity & GeoMultipartEntity> {
    private final GeoMultipartPartManager<T> manager;

    public GeoMultipartPositionWriter(GeoMultipartPartManager<T> manager) {
        this.manager = manager;
    }

    public void set(String trackedBoneName, Vec3 position) {
        this.manager.setPartPose(trackedBoneName, GeoTrackedBonePose.atPosition(position));
    }

    public void set(String trackedBoneName, double x, double y, double z) {
        this.set(trackedBoneName, new Vec3(x, y, z));
    }

    /** Position given as an offset rotated by the owner body yaw. */
    public void setYawOffset(String trackedBoneName, double x, double y, double z) {
        Vec3 position = this.manager.resolveYawOffset(x, y, z);
        Quaternionf rotation = new Quaternionf().rotateY((float) Math.toRadians(-this.manager.getOwnerBodyYaw()));
        this.setPose(trackedBoneName, new GeoTrackedBonePose(position, rotation));
    }

    public void setPose(String trackedBoneName, GeoTrackedBonePose pose) {
        this.manager.setPartPose(trackedBoneName, pose);
    }

    public void setPose(String trackedBoneName, Vec3 position, Quaternionf rotation) {
        this.setPose(trackedBoneName, new GeoTrackedBonePose(position, rotation));
    }

    /** Applies a whole evaluated pose map without exposing the manager to animation runtimes. */
    public void setPoses(Map<String, GeoTrackedBonePose> poses) {
        this.manager.applyTrackedBonePoses(poses);
    }

    public T getOwner() {
        return this.manager.getOwner();
    }
}

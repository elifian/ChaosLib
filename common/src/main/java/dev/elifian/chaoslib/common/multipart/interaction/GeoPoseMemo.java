package dev.elifian.chaoslib.common.multipart.interaction;

import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;

public final class GeoPoseMemo<V> {
    private GeoTrackedBonePose newerPose;
    private V newerValue;
    private GeoTrackedBonePose olderPose;
    private V olderValue;

    public V get(GeoTrackedBonePose pose) {
        if (pose == this.newerPose) {
            return this.newerValue;
        }
        return pose == this.olderPose ? this.olderValue : null;
    }

    public V put(GeoTrackedBonePose pose, V value) {
        this.olderPose = this.newerPose;
        this.olderValue = this.newerValue;
        this.newerPose = pose;
        this.newerValue = value;
        return value;
    }
}

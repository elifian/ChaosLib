package dev.elifian.chaoslib.common.model;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;

import java.util.Set;

public interface GeoTrackingPolicy<T extends GeoAnimatable> {
    Set<String> getTrackedBones(T animatable);
}

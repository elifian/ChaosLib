package dev.elifian.chaoslib.model;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;

import java.util.Set;

public interface GeoTrackingPolicy<T extends GeoAnimatable> {
    Set<String> getTrackedBones(T animatable);
}

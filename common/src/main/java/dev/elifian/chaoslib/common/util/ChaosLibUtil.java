package dev.elifian.chaoslib.common.util;

import dev.elifian.chaoslib.common.animatable.cache.AnimatableInstanceCache;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;

public final class ChaosLibUtil {
    private ChaosLibUtil() {
    }

    public static AnimatableInstanceCache createInstanceCache(GeoAnimatable animatable) {
        return new AnimatableInstanceCache(animatable);
    }
}

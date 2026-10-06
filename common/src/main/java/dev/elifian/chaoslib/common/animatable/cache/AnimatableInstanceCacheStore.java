package dev.elifian.chaoslib.common.animatable.cache;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class AnimatableInstanceCacheStore {
    private static final Map<GeoAnimatable, AnimatableInstanceCache> CACHES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<CacheAccess> LAST_ACCESS = ThreadLocal.withInitial(CacheAccess::new);

    private AnimatableInstanceCacheStore() {
    }

    public static AnimatableInstanceCache get(GeoAnimatable animatable) {
        CacheAccess lastAccess = LAST_ACCESS.get();
        if (lastAccess.animatable == animatable && lastAccess.cache != null) {
            return lastAccess.cache;
        }

        AnimatableInstanceCache cache;
        synchronized (CACHES) {
            cache = CACHES.get(animatable);
            if (cache == null) {
                cache = new AnimatableInstanceCache(animatable);
                CACHES.put(animatable, cache);
            }
        }

        lastAccess.animatable = animatable;
        lastAccess.cache = cache;
        return cache;
    }

    private static final class CacheAccess {
        private GeoAnimatable animatable;
        private AnimatableInstanceCache cache;
    }
}

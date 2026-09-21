package dev.elifian.chaoslib.animatable.cache;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimatableManager;

import java.util.EnumMap;
import java.util.Map;

/** Holds one animation controller set per {@link AnimationRuntimeSide}. */
public final class AnimatableInstanceCache {
    private final GeoAnimatable animatable;
    private final Map<AnimationRuntimeSide, AnimatableManager<?>> managers = new EnumMap<>(AnimationRuntimeSide.class);

    public AnimatableInstanceCache(GeoAnimatable animatable) {
        this.animatable = animatable;
    }

    public GeoAnimatable getAnimatable() {
        return this.animatable;
    }

    public <T extends GeoAnimatable> AnimatableManager<T> getManager() {
        return this.getManager(AnimationRuntimeSide.CLIENT_VISUAL);
    }

    @SuppressWarnings("unchecked")
    public <T extends GeoAnimatable> AnimatableManager<T> getManager(AnimationRuntimeSide side) {
        AnimatableManager<?> manager = this.managers.get(side);
        if (manager != null) {
            return (AnimatableManager<T>) manager;
        }

        synchronized (this) {
            return (AnimatableManager<T>) this.managers.computeIfAbsent(
                    side,
                    key -> AnimatableManager.create((T) this.animatable)
            );
        }
    }
}

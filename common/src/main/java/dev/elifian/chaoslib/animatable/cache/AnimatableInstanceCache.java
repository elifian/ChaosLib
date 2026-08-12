package dev.elifian.chaoslib.animatable.cache;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimatableManager;

/** Holds one animation controller set per {@link AnimationRuntimeSide}. */
public final class AnimatableInstanceCache {
    private final GeoAnimatable animatable;
    private volatile AnimatableManager<?> clientManager;
    private volatile AnimatableManager<?> serverManager;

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
        AnimatableManager<?> manager = side == AnimationRuntimeSide.SERVER_AUTHORITATIVE
                ? this.serverManager
                : this.clientManager;
        if (manager != null) {
            return (AnimatableManager<T>) manager;
        }

        synchronized (this) {
            if (side == AnimationRuntimeSide.SERVER_AUTHORITATIVE) {
                if (this.serverManager == null) {
                    this.serverManager = AnimatableManager.create((T) this.animatable);
                }
                return (AnimatableManager<T>) this.serverManager;
            }
            if (this.clientManager == null) {
                this.clientManager = AnimatableManager.create((T) this.animatable);
            }
            return (AnimatableManager<T>) this.clientManager;
        }
    }
}

package dev.elifian.chaoslib.common.api.animatable;

import dev.elifian.chaoslib.common.animatable.cache.AnimatableInstanceCache;
import dev.elifian.chaoslib.common.animatable.cache.AnimatableInstanceCacheStore;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.network.GeoAnimationSync;

/** Object animated by ChaosLib controllers. */
@ChaosApi.Since("2.2.0")
public interface GeoAnimatable {
    void registerControllers(AnimatableManager.ControllerRegistrar controllers);

    default AnimatableInstanceCache getAnimatableInstanceCache() {
        return AnimatableInstanceCacheStore.get(this);
    }

    default double getTick() {
        return 0.0d;
    }

    /** Key that changes whenever the visible pose changes. */
    default Object getPoseKey() {
        return this;
    }

    /** For entities: false ticks this mob on the client together with the game tick instead of spreading it. */
    default boolean spreadsClientTicks() {
        return true;
    }

    default void triggerAnimation(RawAnimation animation) {
        triggerAnimation(animation, AnimationPlaybackController.BlendMode.ADDITIVE);
    }

    /** Starts the animation locally, or on every tracking client when called for a server-side entity. */
    default void triggerAnimation(RawAnimation animation, AnimationPlaybackController.BlendMode blendMode) {
        GeoAnimationSync.trigger(this, animation, blendMode);
    }
}

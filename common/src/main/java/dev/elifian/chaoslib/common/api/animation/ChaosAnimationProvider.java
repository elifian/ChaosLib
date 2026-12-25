package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;

/**
 * Controllers of an entity or block entity whose class does not implement
 * {@link dev.elifian.chaoslib.common.api.animatable.GeoAnimatable}, registered through {@link ChaosAnimations}. Runs
 * once per instance, on each side, when the instance is first animated; controllers take {@code animated} as their
 * animatable and reach the instance through {@link ChaosAnimated#owner()}.
 */
@ChaosApi.Since("3.1.0")
@FunctionalInterface
public interface ChaosAnimationProvider<O> {
    void registerControllers(ChaosAnimated<O> animated, AnimatableManager.ControllerRegistrar controllers);
}

package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;

import java.util.function.Function;

final class FunctionalAnimationGraphState<T extends GeoAnimatable> implements AnimationGraphState<T> {
    private final Function<T, RawAnimation> resolver;

    FunctionalAnimationGraphState(Function<T, RawAnimation> resolver) {
        this.resolver = resolver;
    }

    @Override
    public RawAnimation animation(T animatable) {
        return this.resolver.apply(animatable);
    }
}

package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;

import java.util.function.Function;

/** State node of an {@link AnimationGraph}. */
@ChaosApi.Since("2.2.0")
public interface AnimationGraphState<T extends GeoAnimatable> {
    RawAnimation animation(T animatable);

    static <T extends GeoAnimatable> AnimationGraphState<T> of(Function<T, RawAnimation> resolver) {
        return new FunctionalAnimationGraphState<>(resolver);
    }
}

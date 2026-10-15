package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;

/** Transition conditions of an {@link AnimationGraph}. */
@ChaosApi.Since("2.2.0")
public enum AnimationCondition {
    ALWAYS {
        @Override
        public <T extends GeoAnimatable> boolean test(AnimationState<T> state,
                AnimationPlaybackController<T> controller, double animationTick) {
            return true;
        }
    },
    MOVING {
        @Override
        public <T extends GeoAnimatable> boolean test(AnimationState<T> state,
                AnimationPlaybackController<T> controller, double animationTick) {
            return state.isMoving();
        }
    },
    IDLE {
        @Override
        public <T extends GeoAnimatable> boolean test(AnimationState<T> state,
                AnimationPlaybackController<T> controller, double animationTick) {
            return !state.isMoving();
        }
    };

    public abstract <T extends GeoAnimatable> boolean test(AnimationState<T> state,
            AnimationPlaybackController<T> controller, double animationTick);
}

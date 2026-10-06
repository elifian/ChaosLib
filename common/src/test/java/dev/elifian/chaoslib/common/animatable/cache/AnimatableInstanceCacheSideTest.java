package dev.elifian.chaoslib.common.animatable.cache;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.PlayState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class AnimatableInstanceCacheSideTest {
    @Test
    void sidesProcessIndependently() {
        TestAnimatable animatable = new TestAnimatable();
        AnimatableInstanceCache cache = new AnimatableInstanceCache(animatable);
        AnimatableManager<TestAnimatable> client = cache.getManager(AnimationRuntimeSide.CLIENT_VISUAL);
        AnimatableManager<TestAnimatable> server = cache.getManager(AnimationRuntimeSide.SERVER_AUTHORITATIVE);

        client.process(new AnimationState<>(animatable, 0.0f));

        assertEquals(PlayState.CONTINUE, client.getControllers().get(0).getLastPlayState());
        assertEquals(PlayState.STOP, server.getControllers().get(0).getLastPlayState());
    }

    private static final class TestAnimatable implements GeoAnimatable {
        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new AnimationController<TestAnimatable>(
                    this,
                    0,
                    state -> state.setAndContinue(RawAnimation.begin().thenLoop("test"))
            ));
        }
    }
}

package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GeoAnimationTransitionTest {
    @Test
    void clipStartSurvivesTransitionEnd() {
        TestAnimatable animatable = new TestAnimatable();
        AnimationController<TestAnimatable> controller = switchingController(animatable);

        for (int tick = 0; tick <= 7; tick++) {
            controller.process(new AnimationState<>(animatable, tick));
        }

        assertEquals(1.0d, controller.getAnimationStartedTick(), 1.0e-9d);
    }

    @Test
    void outOfOrderSampleSkipsAdvance() {
        TestAnimatable animatable = new TestAnimatable();
        AnimationController<TestAnimatable> controller = new AnimationController<>(animatable, "first");

        controller.process(new AnimationState<>(animatable, 10.0f));
        controller.process(new AnimationState<>(animatable, 11.0f));
        controller.process(new AnimationState<>(animatable, 10.5f));
        controller.process(new AnimationState<>(animatable, 11.5f));

        assertEquals(11.5d, controller.getAccumulatedAnimationTick(), 1.0e-9d);
    }

    @Test
    void transitionProgress() {
        TestAnimatable animatable = new TestAnimatable();
        AnimationController<TestAnimatable> controller = switchingController(animatable);

        controller.process(new AnimationState<>(animatable, 0.0f));
        controller.process(new AnimationState<>(animatable, 1.0f));
        controller.process(new AnimationState<>(animatable, 3.0f));

        assertEquals(0.4d, controller.getTransitionProgress(3.0d), 1.0e-9d);
    }

    @Test
    void outOfOrderSampleKeepsProgress() {
        TestAnimatable animatable = new TestAnimatable();
        AnimationController<TestAnimatable> controller = switchingController(animatable);

        controller.process(new AnimationState<>(animatable, 0.0f));
        controller.process(new AnimationState<>(animatable, 1.0f));
        controller.process(new AnimationState<>(animatable, 3.0f));
        controller.process(new AnimationState<>(animatable, 2.5f));

        assertEquals(0.4d, controller.getTransitionProgress(2.5d), 1.0e-9d);
    }

    private static AnimationController<TestAnimatable> switchingController(TestAnimatable animatable) {
        return new AnimationController<>(
                animatable, 5, state -> state.setAndContinue(
                        RawAnimation.begin().thenLoop(state.getAnimationTick() < 1.0d ? "first" : "second"))
        );
    }

    private static final class TestAnimatable implements GeoAnimatable {
        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }

        @Override
        public double getTick() {
            return 0.0d;
        }
    }
}

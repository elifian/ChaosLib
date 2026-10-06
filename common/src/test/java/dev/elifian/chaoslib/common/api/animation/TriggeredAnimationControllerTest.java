package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TriggeredAnimationControllerTest {
    @Test
    void triggerAddsController() {
        TestAnimatable animatable = new TestAnimatable();
        AnimatableManager<TestAnimatable> manager = AnimatableManager.create(animatable);

        assertEquals(0, manager.getPlaybackControllers().size());
        manager.triggerAnimation(RawAnimation.begin().thenPlay("animation.react"));
        assertEquals(1, manager.getPlaybackControllers().size());
    }

    @Test
    void oneShotKeepsStartTick() {
        TestAnimatable animatable = new TestAnimatable();
        AnimatableManager<TestAnimatable> manager = AnimatableManager.create(animatable);
        manager.triggerAnimation(RawAnimation.begin().thenPlay("animation.react"));
        manager.process(new AnimationState<>(animatable, 0.0f));

        animatable.tick = 5.0d;
        manager.process(new AnimationState<>(animatable, 0.0f));

        assertEquals(0.0d, manager.getPlaybackControllers().get(0).getAnimationStartedTick());
    }

    @Test
    void retriggerRestartsAnimation() {
        TestAnimatable animatable = new TestAnimatable();
        AnimatableManager<TestAnimatable> manager = AnimatableManager.create(animatable);
        RawAnimation animation = RawAnimation.begin().thenPlay("animation.react");
        manager.triggerAnimation(animation);
        manager.process(new AnimationState<>(animatable, 0.0f));

        animatable.tick = 8.0d;
        manager.triggerAnimation(animation);
        manager.process(new AnimationState<>(animatable, 0.0f));

        assertEquals(8.0d, manager.getPlaybackControllers().get(0).getAnimationStartedTick());
    }

    private static final class TestAnimatable implements GeoAnimatable {
        private double tick;

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }

        @Override
        public double getTick() {
            return this.tick;
        }
    }
}

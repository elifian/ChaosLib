package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController.BlendMode;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GeoAnimationBlendModeTest {
    @Test
    void averageMixesRotations() {
        assertEquals(0.34906585f, rotationZ(BlendMode.AVERAGE), 1.0e-5f);
    }

    @Test
    void additiveSumsRotations() {
        assertEquals(0.6981317f, rotationZ(BlendMode.ADDITIVE), 1.0e-5f);
    }

    private static float rotationZ(BlendMode blendMode) {
        TestAnimatable animatable = new TestAnimatable();
        AnimationState<TestAnimatable> state = new AnimationState<>(animatable, 0.0f);
        AnimationController<TestAnimatable> first = new AnimationController<>(animatable, RawAnimation.begin().thenLoop("first")).blendMode(blendMode);
        AnimationController<TestAnimatable> second = new AnimationController<>(animatable, RawAnimation.begin().thenLoop("second")).blendMode(blendMode);
        first.process(state);
        second.process(state);

        GeoAnimationData data = new GeoAnimationData(Map.of("first", clip(30.0d), "second", clip(10.0d)));
        GeoBone bone = new GeoBone(null, "root", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        GeoAnimationRuntime.applyAnimations(data, List.of(first, second), state, name -> Optional.of(bone));
        return bone.getRotZ();
    }

    private static GeoAnimationData.AnimationClip clip(double zDegrees) {
        GeoAnimationData.Channel rotation = GeoAnimationData.Channel.constant(
                GeoAnimationData.VectorExpression.constant(0.0d, 0.0d, zDegrees)
        );
        GeoAnimationData.BoneAnimation bone = new GeoAnimationData.BoneAnimation(null, rotation, null);
        return new GeoAnimationData.AnimationClip(true, 1.0f, Map.of("root", bone));
    }

    private static final class TestAnimatable implements GeoAnimatable {
        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }
    }
}

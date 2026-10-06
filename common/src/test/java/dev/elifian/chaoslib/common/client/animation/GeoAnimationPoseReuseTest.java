package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GeoAnimationPoseReuseTest {
    @Test
    void repeatedEvaluationKeepsRotation() {
        assertEquals(0.2617994f, evaluateRotationZ(15.0d), 1.0e-6f);
        assertEquals(0.2617994f, evaluateRotationZ(15.0d), 1.0e-6f);
    }

    @Test
    void changedClipChangesRotation() {
        assertEquals(0.2617994f, evaluateRotationZ(15.0d), 1.0e-6f);
        assertEquals(0.5235988f, evaluateRotationZ(30.0d), 1.0e-6f);
    }

    private static float evaluateRotationZ(double zDegrees) {
        TestAnimatable animatable = new TestAnimatable();
        AnimationState<TestAnimatable> state = new AnimationState<>(animatable, 0.0f);
        AnimationController<TestAnimatable> controller = new AnimationController<>(animatable, RawAnimation.begin().thenLoop("clip"))
                .blendMode(AnimationPlaybackController.BlendMode.AVERAGE);
        controller.process(state);

        GeoAnimationData.Channel rotation = GeoAnimationData.Channel.constant(
                GeoAnimationData.VectorExpression.constant(0.0d, 0.0d, zDegrees)
        );
        GeoAnimationData.BoneAnimation boneAnimation = new GeoAnimationData.BoneAnimation(null, rotation, null);
        GeoAnimationData data = new GeoAnimationData(Map.of("clip", new GeoAnimationData.AnimationClip(true, 1.0f, Map.of("root", boneAnimation))));
        GeoBone bone = new GeoBone(null, "root", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);

        return GeoAnimationRuntime.evaluateBonePoses(data, List.of(controller), state.getAnimationTick(), state, name -> Optional.of(bone))
                .get("root").rotationZ();
    }

    private static final class TestAnimatable implements GeoAnimatable {
        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }
    }
}

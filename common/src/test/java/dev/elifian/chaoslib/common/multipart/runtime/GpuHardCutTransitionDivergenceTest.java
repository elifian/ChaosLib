package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GpuHardCutTransitionDivergenceTest {
    private static final GeoAnimationData DATA = new GeoAnimationData(Map.of(
            "idle", clip("0"),
            "fly", clip("90.0")
    ));
    private static final GeoBone BONE = new GeoBone(null, "root", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);

    @Test
    void transitionBlendsHalfway() {
        assertEquals(0.7853982f, serverRotationZ(10), 1.0e-4f);
        assertEquals(1.5707964f, clipRotationZ("fly"), 1.0e-4f);
    }

    @Test
    void transitionEndsOnNewClip() {
        assertEquals(1.5707964f, serverRotationZ(20), 1.0e-4f);
    }

    private static float serverRotationZ(int lastTick) {
        TestAnimatable animatable = new TestAnimatable();
        AnimationController<TestAnimatable> controller = new AnimationController<>(
                animatable, 10, state -> state.setAndContinue(
                        RawAnimation.begin().thenLoop(state.getAnimationTick() < 5 ? "idle" : "fly"))
        );
        AnimationState<TestAnimatable> state = null;
        for (int tick = 0; tick <= lastTick; tick++) {
            state = new AnimationState<>(animatable, tick);
            controller.process(state);
        }
        return GeoAnimationRuntime.evaluateBonePoses(DATA, List.of(controller), lastTick, state, name -> Optional.of(BONE))
                .get("root").rotationZ();
    }

    private static float clipRotationZ(String clipName) {
        return GeoAnimationRuntime.evaluateClipPose(DATA, clipName, 0.25f, name -> Optional.of(BONE)).get("root").rotationZ();
    }

    private static GeoAnimationData.AnimationClip clip(String rotationZDegrees) {
        GeoAnimationData.Channel rotation = GeoAnimationData.Channel.constant(
                new GeoAnimationData.VectorExpression(
                        MolangRuntime.parse("0"),
                        MolangRuntime.parse("0"),
                        MolangRuntime.parse(rotationZDegrees)
                )
        );
        GeoAnimationData.BoneAnimation bone = new GeoAnimationData.BoneAnimation(null, rotation, null);
        return new GeoAnimationData.AnimationClip(true, 4.0f, Map.of("root", bone));
    }

    private static final class TestAnimatable implements GeoAnimatable {
        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }
    }
}

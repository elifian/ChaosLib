package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** Clip playback and transition state of one controller, shared by every animation backend. */
@ChaosApi.Since("2.2.0")
public interface AnimationPlaybackController<T extends GeoAnimatable> {
    enum BlendMode {
        /** Averages this controller with other controllers affecting the same channel. */
        AVERAGE,
        /** Adds position, rotation, and scale deltas to the pose produced by lower-priority controllers. */
        ADDITIVE,
        OVERRIDE
    }

    @Nullable RawAnimation getCurrentAnimation();

    @Nullable RawAnimation getPreviousAnimation();

    double getAnimationStartedTick();

    double getPreviousAnimationStartedTick();

    double getTransitionStartedTick();

    double getTransitionProgress(double currentTick);

    int getTransitionLengthTicks();

    double getAnimationSpeed();

    double getAccumulatedAnimationTick();

    boolean didStartTransitionThisTick();

    Map<String, TransitionBonePose> getTransitionBonePoses();

    default int getPriority() {
        return 0;
    }

    default BlendMode getBlendMode() {
        return BlendMode.ADDITIVE;
    }

    PlayState process(AnimationState<T> state);

    record TransitionBonePose(
            float posX,
            float posY,
            float posZ,
            float rotX,
            float rotY,
            float rotZ,
            float scaleX,
            float scaleY,
            float scaleZ,
            boolean hasPosition,
            boolean hasRotation,
            boolean hasScale
    ) {
        public TransitionBonePose(
                float posX,
                float posY,
                float posZ,
                float rotX,
                float rotY,
                float rotZ,
                float scaleX,
                float scaleY,
                float scaleZ
        ) {
            this(posX, posY, posZ, rotX, rotY, rotZ, scaleX, scaleY, scaleZ, true, true, true);
        }
    }
}

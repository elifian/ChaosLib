package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.api.animation.RawAnimation;

/** A named {@link ChaosRetainedEntityPose}; declare one {@code static final} constant per pose. */
public record SimpleChaosRetainedEntityPose(RawAnimation clip, String clipName, int transitionTicks)
        implements ChaosRetainedEntityPose {
    public SimpleChaosRetainedEntityPose(RawAnimation clip, String clipName) {
        this(clip, clipName, 0);
    }
}

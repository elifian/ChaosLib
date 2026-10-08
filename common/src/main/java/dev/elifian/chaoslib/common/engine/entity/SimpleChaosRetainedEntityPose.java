package dev.elifian.chaoslib.common.engine.entity;

import dev.elifian.chaoslib.common.api.animation.RawAnimation;

public record SimpleChaosRetainedEntityPose(RawAnimation clip, String clipName, int transitionTicks)
        implements ChaosRetainedEntityPose {
    public SimpleChaosRetainedEntityPose(RawAnimation clip, String clipName) {
        this(clip, clipName, 0);
    }
}

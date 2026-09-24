package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.api.animation.RawAnimation;

public record SimpleChaosRetainedEntityPose(RawAnimation clip, String clipName, int transitionTicks)
        implements ChaosRetainedEntityPose {
    public SimpleChaosRetainedEntityPose(RawAnimation clip, String clipName) {
        this(clip, clipName, 0);
    }
}

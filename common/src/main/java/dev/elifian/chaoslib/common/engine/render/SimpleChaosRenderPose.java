package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import org.jetbrains.annotations.Nullable;

public record SimpleChaosRenderPose(@Nullable RawAnimation animation, @Nullable String clipName, float animationSpeed)
        implements ChaosRenderPose {
    public SimpleChaosRenderPose(@Nullable RawAnimation animation, @Nullable String clipName) {
        this(animation, clipName, clipName == null ? 0.0f : 1.0f);
    }
}

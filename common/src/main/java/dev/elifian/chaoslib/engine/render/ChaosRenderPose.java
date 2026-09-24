package dev.elifian.chaoslib.engine.render;

import dev.elifian.chaoslib.api.animation.RawAnimation;
import org.jetbrains.annotations.Nullable;

public interface ChaosRenderPose {
    @Nullable
    RawAnimation animation();
    @Nullable
    String clipName();

    default float animationSpeed() {
        return 1.0f;
    }

    default int transitionTicks() {
        return 0;
    }
}

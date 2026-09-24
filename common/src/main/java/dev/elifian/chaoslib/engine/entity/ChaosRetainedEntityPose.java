package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.api.animation.RawAnimation;
import dev.elifian.chaoslib.engine.render.ChaosRenderPose;

public interface ChaosRetainedEntityPose extends ChaosRenderPose {
    RawAnimation clip();

    @Override
    default RawAnimation animation() {
        return clip();
    }
}

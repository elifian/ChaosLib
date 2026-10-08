package dev.elifian.chaoslib.common.engine.entity;

import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.engine.render.ChaosRenderPose;

public interface ChaosRetainedEntityPose extends ChaosRenderPose {
    RawAnimation clip();

    @Override
    default RawAnimation animation() {
        return clip();
    }
}

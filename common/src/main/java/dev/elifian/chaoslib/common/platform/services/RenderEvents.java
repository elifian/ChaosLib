package dev.elifian.chaoslib.common.platform.services;

import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;

public interface RenderEvents {
    void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener);
}

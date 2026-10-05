package dev.elifian.chaoslib.common.platform.services;

import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;

public interface RenderEventHelper {
    void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener);
}

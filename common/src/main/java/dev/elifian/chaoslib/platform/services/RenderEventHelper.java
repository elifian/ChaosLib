package dev.elifian.chaoslib.platform.services;

import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageListener;

public interface RenderEventHelper {
    void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener);
}

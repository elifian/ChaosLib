package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.common.platform.services.RenderEvents;

public final class FabricRenderEvents implements RenderEvents {
    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        ChaosWorldRenderStageDispatcher.addListener(listener);
    }
}

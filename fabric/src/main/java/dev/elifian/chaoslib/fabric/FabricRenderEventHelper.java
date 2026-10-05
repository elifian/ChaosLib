package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.common.platform.services.RenderEventHelper;

public final class FabricRenderEventHelper implements RenderEventHelper {
    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        ChaosWorldRenderStageDispatcher.addListener(listener);
    }
}

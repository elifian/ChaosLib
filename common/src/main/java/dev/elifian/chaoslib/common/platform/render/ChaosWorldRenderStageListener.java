package dev.elifian.chaoslib.common.platform.render;

@FunctionalInterface
public interface ChaosWorldRenderStageListener {
    void onWorldRenderStage(ChaosWorldRenderContext context);
}

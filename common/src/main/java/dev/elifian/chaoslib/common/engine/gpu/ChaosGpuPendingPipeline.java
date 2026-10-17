package dev.elifian.chaoslib.common.engine.gpu;

public interface ChaosGpuPendingPipeline {
    boolean isReady();

    ChaosGpuPipeline finish();

    void cancel();
}

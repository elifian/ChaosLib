package dev.elifian.chaoslib.common.engine.gpu;

public interface ChaosGpuTimer extends ChaosGpuResource {
    int scopeCount();

    boolean beginFrame();

    void begin(int scope);

    void end(int scope);

    void endFrame();

    boolean collect(long[] elapsedNanos);
}

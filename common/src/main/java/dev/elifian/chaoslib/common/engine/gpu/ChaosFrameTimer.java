package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.tick.ChaosClock;

public final class ChaosFrameTimer {
    private final long[] cpuStartNanos;
    private final ChaosGpuTimer gpu;
    private int gpuSampleInterval = 1;
    private int framesSinceGpuSample;
    private boolean isTimingGpu;

    public ChaosFrameTimer(int scopeCount) {
        this.cpuStartNanos = new long[scopeCount];
        this.gpu = null;
    }

    public ChaosFrameTimer(ChaosGpuExecutor executor, String label, int scopeCount, int gpuMarkersPerFrame) {
        this.cpuStartNanos = new long[scopeCount];
        this.gpu = executor.supports(ChaosGpuFeature.TIMER_QUERY) ? executor.createTimer(label, scopeCount, gpuMarkersPerFrame) : null;
    }

    public boolean hasGpu() {
        return this.gpu != null;
    }

    public void setGpuSampleInterval(int frames) {
        this.gpuSampleInterval = frames;
    }

    public void beginFrame() {
        if (this.gpu == null || ++this.framesSinceGpuSample < this.gpuSampleInterval) return;
        this.isTimingGpu = this.gpu.beginFrame();
        if (this.isTimingGpu) this.framesSinceGpuSample = 0;
    }

    public void begin(int scope, boolean onGpu) {
        if (onGpu && this.isTimingGpu) this.gpu.begin(scope);
        this.cpuStartNanos[scope] = ChaosClock.nanos();
    }

    public long end(int scope, boolean onGpu) {
        long cpuNanos = ChaosClock.elapsed(this.cpuStartNanos[scope], ChaosClock.nanos());
        if (onGpu && this.isTimingGpu) this.gpu.end(scope);
        return cpuNanos;
    }

    public boolean endFrame() {
        boolean wasTimingGpu = this.isTimingGpu;
        if (wasTimingGpu) this.gpu.endFrame();
        this.isTimingGpu = false;
        return wasTimingGpu;
    }

    public boolean collectGpu(long[] elapsedNanos) {
        return this.gpu != null && this.gpu.collect(elapsedNanos);
    }

    public void close() {
        if (this.gpu != null) this.gpu.close();
    }
}

package dev.elifian.chaoslib.common.engine.gpu;

public interface ChaosGpuBuffer extends ChaosGpuResource {
    long size();

    ChaosGpuBufferUsage usage();
}

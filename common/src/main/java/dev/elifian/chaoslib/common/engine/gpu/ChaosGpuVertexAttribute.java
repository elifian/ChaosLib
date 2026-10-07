package dev.elifian.chaoslib.common.engine.gpu;

public record ChaosGpuVertexAttribute(
        int location,
        ChaosGpuBuffer buffer,
        int components,
        ChaosGpuAttributeType type,
        Kind kind,
        int stride,
        long offset,
        int divisor
) {
    public enum Kind {
        FLOAT,
        NORMALIZED,
        INTEGER
    }
}

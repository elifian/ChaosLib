package dev.elifian.chaoslib.common.engine.gpu;

public record ChaosGpuDepthTarget(ChaosGpuTexture texture, int width, int height, boolean compareEnabled, boolean reversedZ) {
}

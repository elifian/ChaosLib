package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderSources;

public record ChaosGpuShaderSource(String label, String resourcePath, String inlineSource, boolean raw) {
    public static ChaosGpuShaderSource resource(String resourcePath) {
        return new ChaosGpuShaderSource(resourcePath, resourcePath, null, false);
    }

    public static ChaosGpuShaderSource inline(String label, String source) {
        return new ChaosGpuShaderSource(label, null, source, false);
    }

    public static ChaosGpuShaderSource raw(String label, String source) {
        return new ChaosGpuShaderSource(label, null, source, true);
    }

    public String text() {
        if (this.inlineSource == null) {
            return ChaosGpuShaderSources.load(this.resourcePath);
        }
        return this.raw ? this.inlineSource : ChaosGpuLayout.inject(this.inlineSource);
    }
}

package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Shader stage source. {@code spirv}, when present, is a complete SPIR-V module for the same stage that backends with
 * {@link ChaosGpuFeature#SPIRV_SHADER} compile instead of the text; it must declare explicit bindings, write Vulkan clip
 * depth itself and leave specialization constant 0 to the backend's reversed-Z flag.
 */
public record ChaosGpuShaderSource(String label, String resourcePath, String inlineSource, boolean raw, int[] spirv) {
    public static ChaosGpuShaderSource resource(String resourcePath) {
        return new ChaosGpuShaderSource(resourcePath, resourcePath, null, false, null);
    }

    public static ChaosGpuShaderSource inline(String label, String source) {
        return new ChaosGpuShaderSource(label, null, source, false, null);
    }

    public static ChaosGpuShaderSource raw(String label, String source) {
        return new ChaosGpuShaderSource(label, null, source, true, null);
    }

    /** Raw GLSL for backends that compile text, with the SPIR-V module of the same stage next to it. */
    @ChaosApi.Since("3.1.0")
    public static ChaosGpuShaderSource spirv(String label, String source, int[] words) {
        return new ChaosGpuShaderSource(label, null, source, true, words.clone());
    }

    @ChaosApi.Since("3.1.0")
    public boolean hasSpirv() {
        return this.spirv != null;
    }

    public String text() {
        if (this.inlineSource == null) return ChaosGpuShaderSources.load(this.resourcePath);
        return this.raw ? this.inlineSource : ChaosGpuLayout.inject(this.inlineSource);
    }
}

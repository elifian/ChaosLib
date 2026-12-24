package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Binding point of a named shader resource taken from the caller's reflection data, for shaders that cannot declare
 * it themselves ({@link ChaosGpuFeature#EXPLICIT_BINDING} missing). GL sets texture and image units, uniform block
 * bindings and, from GL 4.3, storage block bindings by name after every link; Vulkan uses it for resources its SPIR-V
 * compiler would otherwise number itself. An explicit binding in the shader text wins on Vulkan.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuResourceBinding(String name, Kind kind, int binding) {
    public enum Kind {
        TEXTURE,
        IMAGE,
        UNIFORM_BLOCK,
        STORAGE_BLOCK
    }

    public ChaosGpuResourceBinding {
        if (binding < 0) throw new IllegalArgumentException("Resource '" + name + "' has a negative binding");
    }
}

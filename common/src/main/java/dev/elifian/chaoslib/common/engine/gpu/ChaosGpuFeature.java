package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

public enum ChaosGpuFeature {
    TEXTURE_BUFFER,
    INSTANCED_DRAW,
    INSTANCED_ARRAYS,
    TRANSFORM_FEEDBACK,
    GLSL_150,
    GLSL_330,
    GLSL_430,
    UNIFORM_BUFFER,
    SHADER_STORAGE,
    SHADER_IMAGE,
    COMPUTE,
    MEMORY_BARRIER,
    MULTI_DRAW_INDIRECT,
    BUFFER_CLEAR,
    PER_ATTACHMENT_BLEND,
    TESSELLATION,
    FLOAT_RENDER_TARGET,
    TIMER_QUERY,
    @ChaosApi.Since("3.1.0") TEXTURE_2D_ARRAY,
    @ChaosApi.Since("3.1.0") TEXTURE_CUBE,
    /** Views of any level and layer range; without it only a view of the whole texture is possible. */
    @ChaosApi.Since("3.1.0") TEXTURE_VIEW,
    @ChaosApi.Since("3.1.0") SAMPLER_OBJECT,
    /** Shader sources carrying SPIR-V are compiled from it instead of from text. */
    @ChaosApi.Since("3.1.0") SPIRV_SHADER,
    @ChaosApi.Since("3.1.0") SPECIALIZATION_CONSTANT,
    /** Shaders may declare {@code layout(binding = N)}; without it bindings come from {@link ChaosGpuResourceBinding} by name. */
    @ChaosApi.Since("3.1.0") EXPLICIT_BINDING,
    /** Compiled programs or pipeline caches persist on disk between runs. */
    @ChaosApi.Since("3.1.0") PROGRAM_CACHE,
    /** {@link ChaosGpuLoadAction#DONT_CARE} and {@link ChaosGpuStoreAction#DONT_CARE} reach the driver instead of acting as load and store. */
    @ChaosApi.Since("3.1.0") ATTACHMENT_INVALIDATE
}

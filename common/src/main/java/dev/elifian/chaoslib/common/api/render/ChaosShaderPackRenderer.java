package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import org.jetbrains.annotations.Nullable;

/**
 * Shader-pack runtime other than Iris that shades retained geometry. Each bind reads the render state set up by
 * RenderType.setupRenderState and the uniforms of the bound vanilla shader, binds the pack program and its render
 * targets on pass, and returns the program, or null when the pack cannot draw that state. unbindProgram ends a
 * successful bind.
 */
@ChaosApi.Since("2.2.0")
public interface ChaosShaderPackRenderer {
    boolean isActive();

    boolean isRenderingShadow();

    /**
     * Binds the program for engine meshes: vertices at the ATTRIBUTE_PACK_* locations of ChaosGpuLayout, placed by
     * the uniforms of shaders/internal/shaderpack_inject/engine.glsl. With an effect the program also runs the
     * effect's fragment hook as described in ChaosShaderEffect; its mask is shader texture UNIT_ENGINE_EFFECT_MASK
     * of ChaosGpuLayout.
     */
    @Nullable ChaosGpuPipeline bindRetainedProgram(ChaosGpuRenderPass pass, @Nullable ChaosShaderEffect effect);

    /**
     * Binds the program for model-space vertices in the vertex format of the bound vanilla shader, placed by the
     * effect instances of shaders/internal/shaderpack_inject/effect_instances.glsl, and runs both effect hooks.
     */
    @Nullable ChaosGpuPipeline bindEffectProgram(ChaosGpuRenderPass pass, ChaosShaderEffect effect);

    void unbindProgram();

    /** Replaces the previously registered renderer. */
    static void register(ChaosShaderPackRenderer renderer) {
        ChaosShaderPackRendering.register(renderer);
    }
}

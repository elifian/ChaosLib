package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import org.jetbrains.annotations.Nullable;

/**
 * Shader-pack runtime other than Iris that shades ChaosEngine retained geometry. Bound programs read the
 * {@code ATTRIBUTE_PACK_*} vertex locations of {@code ChaosGpuLayout} and declare the uniforms of
 * {@code assets/chaoslib/shaders/internal/shaderpack_inject/engine.glsl}.
 */
public interface ChaosShaderPackRenderer {
    boolean isActive();

    /**
     * Binds the pack program and its render targets on {@code pass} for the render state set up by
     * {@code RenderType.setupRenderState()}, including its shader and texture.
     *
     * @return the bound pipeline, or {@code null} when the pack cannot draw this state
     */
    @Nullable ChaosGpuPipeline bindRetainedProgram(ChaosGpuRenderPass pass);

    void unbindRetainedProgram();

    /** Replaces the previously registered renderer. */
    static void register(ChaosShaderPackRenderer renderer) {
        ChaosShaderPackRendering.register(renderer);
    }
}

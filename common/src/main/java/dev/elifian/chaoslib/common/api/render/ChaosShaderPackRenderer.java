package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Shader-pack runtime that shades retained geometry. Each bind reads the render state set up by
 * RenderType.setupRenderState and the uniforms of the bound vanilla shader, binds the pack program and its render
 * targets on pass, and returns the program, or null when the pack cannot draw that state. unbindProgram ends a
 * successful bind.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Removed(name = "bindRetainedProgram", descriptor = "(Ldev/elifian/chaoslib/common/engine/gpu/ChaosGpuRenderPass;Ldev/elifian/chaoslib/common/api/shader/ChaosShaderEffect;)Ldev/elifian/chaoslib/common/engine/gpu/ChaosGpuPipeline;", since = "3.1.0")
public interface ChaosShaderPackRenderer {
    boolean isActive();

    /** Whether a pack is loaded and will shade the next frame; unlike isActive this also holds between frames. */
    default boolean isLoaded() {
        return isActive();
    }

    /**
     * Whether the pack shades the engine's meshes. When false the engine leaves entities and block entities to their
     * usual renderers while a pack is loaded, and never calls bindRetainedProgram or bindEffectProgram. Any thread.
     */
    @ChaosApi.Since("26.1")
    default boolean shadesRetainedGeometry() {
        return true;
    }

    boolean isRenderingShadow();

    /** Whether the pack can shade a second world inside a window of its own frame (see enterSecondaryRegion). */
    default boolean supportsSecondaryWorld() {
        return false;
    }

    /**
     * Starts shading a secondary world into a window of the running pack frame: its geometry lands in the pack's
     * G-buffer, is lit with the world's own uniforms and shares the frame's post chain. Valid only while a
     * ChaosSecondaryRegionPass runs. Returns false when the window covers no pixel; no region is open then and
     * the secondary world must not be rendered.
     */
    default boolean enterSecondaryRegion(ChaosSecondaryRegion region) {
        return false;
    }

    /** Ends the region started by enterSecondaryRegion. */
    default void exitSecondaryRegion() {
    }

    /**
     * Binds the program for engine meshes: vertices at the ATTRIBUTE_PACK_* locations of ChaosGpuLayout, placed by
     * the uniforms of shaders/internal/shaderpack_inject/engine.glsl. With an effect the program also runs the
     * effect's fragment hook as described in ChaosShaderEffect; its mask is shader texture UNIT_ENGINE_EFFECT_MASK
     * of ChaosGpuLayout. With a blockEntityBlock the meshes are block entities of that block, which the pack shades
     * under the material ids the block's vanilla block entity renderer gets; one bind covers every instance, so ids
     * that differ per position or block state property are not available.
     */
    @ChaosApi.Since("3.1.0")
    @Nullable ChaosGpuPipeline bindRetainedProgram(ChaosGpuRenderPass pass, @Nullable ChaosShaderEffect effect, @Nullable Block blockEntityBlock);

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

package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.platform.ClientOnly;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

/**
 * Hardware gate for the retained ChaosEngine path.
 *
 * <p>The engine requires OpenGL 4.3: shader storage buffers (instance table, pose bank, visibility lists),
 * compute shaders (culling) and {@code glMultiDrawArraysIndirect} (GPU-authored draw counts). When the gate
 * fails the caller keeps using the existing per-object ChaosLib pipeline.
 */
@ClientOnly
public final class ChaosEngineCapabilities {
    private static Boolean supported;

    private ChaosEngineCapabilities() {
    }

    /** Returns whether the current GL context can run the retained engine. */
    public static boolean isSupported() {
        Boolean cached = supported;
        if (cached != null) {
            return cached;
        }

        boolean result;
        try {
            GLCapabilities capabilities = GL.getCapabilities();
            result = capabilities != null
                    && capabilities.OpenGL43
                    && capabilities.GL_ARB_compute_shader
                    && capabilities.GL_ARB_shader_storage_buffer_object
                    && capabilities.GL_ARB_multi_draw_indirect;
        } catch (IllegalStateException exception) {
            result = false;
        }

        supported = result;
        return result;
    }

    /** Clears the cached probe so a new GL context is re-evaluated. */
    public static void invalidate() {
        supported = null;
    }
}

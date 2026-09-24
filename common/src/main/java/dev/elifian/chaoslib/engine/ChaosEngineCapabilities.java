package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.platform.ClientOnly;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

@ClientOnly
public final class ChaosEngineCapabilities {
    private static Boolean supported;

    private ChaosEngineCapabilities() {
    }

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

    public static void invalidate() {
        supported = null;
    }
}

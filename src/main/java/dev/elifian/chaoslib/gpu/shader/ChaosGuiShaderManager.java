package dev.elifian.chaoslib.gpu.shader;

import dev.elifian.chaoslib.ChaosLib;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Owns ChaosLib's GUI-side core shaders, kept separate from the geo/instancing GPU pipeline
 * ({@link ChaosGpuShaderManager}) since they have an unrelated lifecycle and vertex format.
 */
@OnlyIn(Dist.CLIENT)
public final class ChaosGuiShaderManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/GuiShaders");
    private static ShaderProgram guiBlurShader;

    private ChaosGuiShaderManager() {
    }

    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderProgram(event.getResourceProvider(), ChaosLib.id("gui_blur"), VertexFormats.POSITION_TEXTURE),
                    shader -> guiBlurShader = shader
            );
        } catch (Exception exception) {
            guiBlurShader = null;
            LOGGER.warn("Failed to register ChaosLib GUI blur shader; the overlay will use a plain background", exception);
        }
    }

    public static @Nullable ShaderProgram getGuiBlurShader() {
        return guiBlurShader;
    }
}

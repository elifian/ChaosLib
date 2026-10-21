package dev.elifian.chaoslib.common.gpu.shader;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
//#else
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.elifian.chaoslib.common.ChaosLib;
import net.minecraft.client.renderer.ShaderInstance;
//#endif

@ClientOnly
public final class ChaosGuiShaderManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/GuiShaders");
//#if MC >= 26.3
    //$$ private static final String BLUR_VERTEX_SHADER = "assets/chaoslib/shaders/internal/gui/gui_blur.vsh";
    //$$ private static final String BLUR_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/gui/gui_blur.fsh";
    //$$ private static ChaosGpuPipeline guiBlurPipeline;
//#else
    private static ShaderInstance guiBlurShader;
//#endif

    private ChaosGuiShaderManager() {
    }

    public static void registerShaders(ChaosShaderRegistry registry) {
        try {
            registerBlurShader(registry);
        } catch (Exception exception) {
            clearBlurShader();
            LOGGER.warn("Failed to register ChaosLib GUI blur shader; the overlay will use a plain background", exception);
        }
    }

    private static void registerBlurShader(ChaosShaderRegistry registry) {
//#if MC >= 26.3
        //$$ registry.register(ChaosGpuPipelineDescriptor.draw("chaoslib_gui_blur", ChaosGpuShaderSource.resource(BLUR_VERTEX_SHADER), ChaosGpuShaderSource.resource(BLUR_FRAGMENT_SHADER)), pipeline -> guiBlurPipeline = pipeline);
//#else
        registry.register(ChaosLib.id("gui_blur"), DefaultVertexFormat.POSITION_TEX, shader -> guiBlurShader = shader);
//#endif
    }

    private static void clearBlurShader() {
//#if MC >= 26.3
        //$$ guiBlurPipeline = null;
//#else
        guiBlurShader = null;
//#endif
    }

//#if MC >= 26.3
    //$$ public static @Nullable ChaosGpuPipeline getGuiBlurPipeline() {
        //$$ return guiBlurPipeline;
    //$$ }
//#else
    public static @Nullable ShaderInstance getGuiBlurShader() {
        return guiBlurShader;
    }
//#endif
}

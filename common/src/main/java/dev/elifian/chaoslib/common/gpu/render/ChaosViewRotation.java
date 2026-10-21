package dev.elifian.chaoslib.common.gpu.render;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.joml.Matrix3f;
//#if MC < 26.3
import com.mojang.blaze3d.shaders.Uniform;
import net.minecraft.client.renderer.ShaderInstance;
//#endif

@ClientOnly
public final class ChaosViewRotation {
//#if MC < 26.3
    private static final String UNIFORM_NAME = "IViewRotMat";
//#endif

    private ChaosViewRotation() {
    }

    public static Matrix3f inverseViewRotationMatrix() {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return new Matrix3f().rotation(camera.rotation());
    }

//#if MC < 26.3
    public static void apply(ShaderInstance shader) {
        Uniform uniform = shader.getUniform(UNIFORM_NAME);
        if (uniform != null) uniform.set(inverseViewRotationMatrix());
    }
//#endif
}

package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4fc;

@ClientOnly
public interface ChaosGpuHostGlobals {
    ChaosGpuTexture shaderTexture(int slot);

    Matrix4fc modelViewMatrix();

    Matrix4fc projectionMatrix();

    Matrix4fc textureMatrix();

    float[] shaderColor();

    float fogStart();

    float fogEnd();

    float[] fogColor();

    int fogShape();

    float gameTime();

    float lineWidth();

    ShaderInstance activeShader();
}

package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
//#if MC < 26.3
import net.minecraft.client.renderer.ShaderInstance;
//#endif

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

    static Matrix4f toOpenGlProjection(Matrix4fc reversedZeroToOne, Matrix4f destination) {
        destination.set(reversedZeroToOne);
        return destination
                .m02(reversedZeroToOne.m03() - 2.0f * reversedZeroToOne.m02())
                .m12(reversedZeroToOne.m13() - 2.0f * reversedZeroToOne.m12())
                .m22(reversedZeroToOne.m23() - 2.0f * reversedZeroToOne.m22())
                .m32(reversedZeroToOne.m33() - 2.0f * reversedZeroToOne.m32());
    }
//#if MC < 26.3

    ShaderInstance activeShader();
//#endif
}

//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4fc;

@ClientOnly
final class ChaosGlHostGlobals implements ChaosGpuHostGlobals {
    private final ChaosGlExecutor executor;

    ChaosGlHostGlobals(ChaosGlExecutor executor) {
        this.executor = executor;
    }

    @Override
    public ChaosGpuTexture shaderTexture(int slot) {
        return this.executor.foreignTexture(RenderSystem.getShaderTexture(slot), "host.sampler");
    }

    @Override
    public Matrix4fc modelViewMatrix() {
        return RenderSystem.getModelViewMatrix();
    }

    @Override
    public Matrix4fc projectionMatrix() {
        return RenderSystem.getProjectionMatrix();
    }

    @Override
    public Matrix4fc textureMatrix() {
        return RenderSystem.getTextureMatrix();
    }

    @Override
    public float[] shaderColor() {
        return RenderSystem.getShaderColor();
    }

    @Override
    public float fogStart() {
        return RenderSystem.getShaderFogStart();
    }

    @Override
    public float fogEnd() {
        return RenderSystem.getShaderFogEnd();
    }

    @Override
    public float[] fogColor() {
        return RenderSystem.getShaderFogColor();
    }

    @Override
    public int fogShape() {
        return RenderSystem.getShaderFogShape().getIndex();
    }

    @Override
    public float gameTime() {
        return RenderSystem.getShaderGameTime();
    }

    @Override
    public float lineWidth() {
        return RenderSystem.getShaderLineWidth();
    }

    @Override
    public ShaderInstance activeShader() {
        return RenderSystem.getShader();
    }
}

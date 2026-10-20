//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.host.ChaosShaderColor;
import dev.elifian.chaoslib.common.engine.gpu.host.ChaosTextureMatrix;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

public final class ChaosVkHostGlobals implements ChaosGpuHostGlobals {
    private static final float TICKS_PER_DAY = 24000.0f;
    private static final Matrix4f PROJECTION = new Matrix4f();

    private final ChaosVkExecutor executor;
    private final float[] fogColor = new float[4];

    ChaosVkHostGlobals(ChaosVkExecutor executor) {
        this.executor = executor;
    }

    public static void captureProjection(Matrix4fc reversedZeroToOne) {
        ChaosGpuHostGlobals.toOpenGlProjection(reversedZeroToOne, PROJECTION);
    }

    @Override
    public ChaosGpuTexture shaderTexture(int slot) {
        GameRenderer renderer = Minecraft.getInstance().gameRenderer;
        return switch (slot) {
            case ChaosGpuLayout.UNIT_MAIN -> this.executor.minecraftTexture(TextureAtlas.LOCATION_BLOCKS);
            case ChaosGpuLayout.UNIT_OVERLAY -> this.executor.foreignTexture(renderer.overlayTexture().getTextureView(), ChaosGpuSampler.LINEAR_CLAMP);
            case ChaosGpuLayout.UNIT_LIGHTMAP -> this.executor.foreignTexture(renderer.lightmap(), ChaosGpuSampler.LINEAR_CLAMP);
            default -> null;
        };
    }

    @Override
    public Matrix4fc modelViewMatrix() {
        return RenderSystem.getModelViewStack();
    }

    @Override
    public Matrix4fc projectionMatrix() {
        return PROJECTION;
    }

    @Override
    public Matrix4fc textureMatrix() {
        return ChaosTextureMatrix.get();
    }

    @Override
    public float[] shaderColor() {
        return ChaosShaderColor.get();
    }

    @Override
    public float fogStart() {
        FogData fog = level().cameraRenderState.fogData;
        return Math.min(fog.environmentalStart, fog.renderDistanceStart);
    }

    @Override
    public float fogEnd() {
        FogData fog = level().cameraRenderState.fogData;
        return Math.min(fog.environmentalEnd, fog.renderDistanceEnd);
    }

    @Override
    public float[] fogColor() {
        Vector4f color = level().cameraRenderState.fogData.color;
        this.fogColor[0] = color.x;
        this.fogColor[1] = color.y;
        this.fogColor[2] = color.z;
        this.fogColor[3] = color.w;
        return this.fogColor;
    }

    @Override
    public int fogShape() {
        return 0;
    }

    @Override
    public float gameTime() {
        LevelRenderState level = level();
        return (level.gameTime % (long) TICKS_PER_DAY + level.worldPartialTicks) / TICKS_PER_DAY;
    }

    @Override
    public float lineWidth() {
        return 1.0f;
    }

    private static LevelRenderState level() {
        return Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState;
    }
}

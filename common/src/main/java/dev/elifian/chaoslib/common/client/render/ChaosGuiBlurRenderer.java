package dev.elifian.chaoslib.common.client.render;

import dev.elifian.chaoslib.common.gpu.shader.ChaosGuiShaderManager;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.api.gui.ChaosGuiPasses;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBlend;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCompare;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
//$$ import net.minecraft.client.gui.navigation.ScreenRectangle;
//$$ import net.minecraft.client.renderer.state.WindowRenderState;
//#else
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
//#endif

@ClientOnly
public final class ChaosGuiBlurRenderer {
//#if MC >= 26.3
    //$$ private static final String LABEL = "chaoslib gui blur";
    //$$ private static final String SAMPLER = "Sampler0";
    //$$ private static final int SOURCE_UNIT = 0;
    //$$ private static final int COLOR_ATTACHMENT = 0;
    //$$ private static final int SINGLE_LEVEL = 1;
    //$$ private static final ChaosGpuRenderState STATE = ChaosGpuRenderState.create()
            //$$ .colorWrite(true)
            //$$ .depthWrite(false)
            //$$ .depthTest(ChaosGpuCompare.ALWAYS)
            //$$ .cullMode(ChaosGpuRenderState.CullMode.NONE)
            //$$ .blend(ChaosGpuBlend.OFF);
    //$$ private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    //$$ private static ChaosGpuTexture snapshot;
    //$$ private static ChaosGpuRenderTarget snapshotTarget;
//#else
    private static TextureTarget snapshot;
//#endif

    private ChaosGuiBlurRenderer() {
    }

//#if MC >= 26.3
    //$$ public static void invalidate() {
        //$$ if (snapshot != null) {
            //$$ snapshotTarget.close();
            //$$ snapshot.close();
            //$$ snapshotTarget = null;
            //$$ snapshot = null;
        //$$ }
    //$$ }
//$$
    //$$ public static boolean blur(GuiGraphics context, int x, int y, int width, int height) {
        //$$ ChaosGpuPipeline pipeline = ChaosGuiShaderManager.getGuiBlurPipeline();
        //$$ if (pipeline == null || width <= 0 || height <= 0) return false;
//$$
        //$$ ScreenRectangle rect = new ScreenRectangle(x, y, width, height).transformAxisAligned(context.pose());
        //$$ ChaosGuiPasses.insert(context, () -> draw(pipeline, rect));
        //$$ return true;
    //$$ }
//$$
    //$$ private static void draw(ChaosGpuPipeline pipeline, ScreenRectangle rect) {
        //$$ ChaosGpuExecutor executor = ChaosGpu.executor();
        //$$ ChaosGpuRenderTarget main = executor.mainRenderTarget();
        //$$ int width = main.width();
        //$$ int height = main.height();
        //$$ ensureSnapshot(executor, width, height);
        //$$ executor.blitColor(main, COLOR_ATTACHMENT, snapshotTarget, COLOR_ATTACHMENT, false);
//$$
        //$$ WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
        //$$ try (ChaosGpuRenderPass pass = executor.beginRenderPass(LABEL)) {
            //$$ pass.setPipeline(pipeline);
            //$$ pass.setRenderTarget(main);
            //$$ pass.setRenderState(STATE.viewport(0, 0, width, height));
            //$$ pass.bind(BINDINGS.clear().texture2D(SOURCE_UNIT, snapshot));
            //$$ pass.uniformInt(pipeline.uniform(SAMPLER), SOURCE_UNIT);
            //$$ int left = Math.max(0, rect.left() * window.guiScale);
            //$$ int top = Math.max(0, rect.top() * window.guiScale);
            //$$ int right = Math.min(width, rect.right() * window.guiScale);
            //$$ int bottom = Math.min(height, rect.bottom() * window.guiScale);
            //$$ if (right > left && bottom > top) {
                //$$ pass.setRenderState(STATE.scissor(left, top, right - left, bottom - top));
                //$$ pass.drawFullscreen();
            //$$ }
        //$$ }
    //$$ }
//$$
    //$$ private static void ensureSnapshot(ChaosGpuExecutor executor, int width, int height) {
        //$$ if (snapshot != null && snapshot.width() == width && snapshot.height() == height) return;
        //$$ invalidate();
        //$$ snapshot = executor.createTexture2D(LABEL, ChaosGpuTextureFormat.RGBA8, width, height, SINGLE_LEVEL);
        //$$ executor.setSampler(snapshot, ChaosGpuSampler.NEAREST_CLAMP);
        //$$ snapshotTarget = executor.createRenderTarget(LABEL, new ChaosGpuTexture[] {snapshot}, null);
    //$$ }
//#else
    public static void invalidate() {
        if (snapshot != null) {
            snapshot.destroyBuffers();
            snapshot = null;
        }
    }

    public static boolean blur(GuiGraphics context, int x, int y, int width, int height) {
        ShaderInstance shader = ChaosGuiShaderManager.getGuiBlurShader();
        if (shader == null || width <= 0 || height <= 0) return false;

        Minecraft client = Minecraft.getInstance();
        RenderTarget main = client.getMainRenderTarget();
        int fbWidth = main.width;
        int fbHeight = main.height;
        if (fbWidth <= 0 || fbHeight <= 0) return false;

        try {
            ensureSnapshot(fbWidth, fbHeight);

            ChaosGlInterop.blitColor(main, snapshot, false);
            main.bindWrite(false);

            float scale = (float) client.getWindow().getGuiScale();
            float leftU = (x * scale) / fbWidth;
            float rightU = ((x + width) * scale) / fbWidth;
            float topV = 1.0f - (y * scale) / fbHeight;
            float bottomV = 1.0f - ((y + height) * scale) / fbHeight;

            RenderSystem.setShader(ChaosGuiShaderManager::getGuiBlurShader);
            RenderSystem.setShaderTexture(0, snapshot.getColorTextureId());
            Uniform texelSize = shader.getUniform("BlurTexelSize");
            if (texelSize != null) texelSize.set(1.0f / fbWidth, 1.0f / fbHeight);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();

            drawBlurQuad(context.pose().last().pose(), x, y, width, height, leftU, rightU, topV, bottomV);

            RenderSystem.enableCull();
            return true;
        } catch (Throwable throwable) {
            return false;
        }
    }

    private static void ensureSnapshot(int width, int height) {
        if (snapshot == null) snapshot = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        else if (snapshot.width != width || snapshot.height != height) snapshot.resize(width, height, Minecraft.ON_OSX);
    }
//#endif

//#if MC < 26.3 && MC >= 1.21.1
    //$$ private static void drawBlurQuad(Matrix4f matrix, int x, int y, int width, int height, float leftU, float rightU, float topV, float bottomV) {
        //$$ Tesselator tessellator = Tesselator.getInstance();
        //$$ BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        //$$ buffer.addVertex(matrix, x, y, 0.0f).setUv(leftU, topV);
        //$$ buffer.addVertex(matrix, x, y + height, 0.0f).setUv(leftU, bottomV);
        //$$ buffer.addVertex(matrix, x + width, y + height, 0.0f).setUv(rightU, bottomV);
        //$$ buffer.addVertex(matrix, x + width, y, 0.0f).setUv(rightU, topV);
        //$$ BufferUploader.drawWithShader(buffer.buildOrThrow());
    //$$ }
//#elseif MC < 26.3
    private static void drawBlurQuad(Matrix4f matrix, int x, int y, int width, int height, float leftU, float rightU, float topV, float bottomV) {
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, x, y, 0.0f).uv(leftU, topV).endVertex();
        buffer.vertex(matrix, x, y + height, 0.0f).uv(leftU, bottomV).endVertex();
        buffer.vertex(matrix, x + width, y + height, 0.0f).uv(rightU, bottomV).endVertex();
        buffer.vertex(matrix, x + width, y, 0.0f).uv(rightU, topV).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }
//#endif
}

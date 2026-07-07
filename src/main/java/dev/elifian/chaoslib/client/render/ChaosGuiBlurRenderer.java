package dev.elifian.chaoslib.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.gpu.shader.ChaosGuiShaderManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30C;

/**
 * Blurs the scene already drawn into the main framebuffer behind a small GUI region (a debug panel),
 * cheaply and without a full-screen post pass.
 *
 * <p>The framebuffer cannot be sampled while it is also the draw target (feedback), so the region is first
 * snapshotted into a reusable off-screen framebuffer via {@code glBlitFramebuffer}, then a single Gaussian
 * pass ({@code chaoslib:gui_blur}) samples the snapshot into just the panel rectangle. Because the blurred
 * area is tiny the cost is negligible. Everything is wrapped so any failure (shader missing, GL issue) falls
 * back to no blur rather than breaking the HUD - callers should still draw their own darkening on top.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class ChaosGuiBlurRenderer {
    private static SimpleFramebuffer snapshot;

    private ChaosGuiBlurRenderer() {
    }

    public static void invalidate() {
        if (snapshot != null) {
            snapshot.delete();
            snapshot = null;
        }
    }

    /**
     * Blurs the scene behind the GUI rectangle {@code (x, y, width, height)}. Returns {@code false} (drawing
     * nothing) when blur is unavailable, so the caller can fall back to a plain darkened panel.
     */
    public static boolean blur(DrawContext context, int x, int y, int width, int height) {
        ShaderProgram shader = ChaosGuiShaderManager.getGuiBlurShader();
        if (shader == null || width <= 0 || height <= 0) {
            return false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer main = client.getFramebuffer();
        int fbWidth = main.textureWidth;
        int fbHeight = main.textureHeight;
        if (fbWidth <= 0 || fbHeight <= 0) {
            return false;
        }

        try {
            ensureSnapshot(fbWidth, fbHeight);

            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, main.fbo);
            GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, snapshot.fbo);
            GlStateManager._glBlitFrameBuffer(
                    0, 0, fbWidth, fbHeight,
                    0, 0, fbWidth, fbHeight,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST
            );
            main.beginWrite(false);

            float scale = (float) client.getWindow().getScaleFactor();
            float leftU = (x * scale) / fbWidth;
            float rightU = ((x + width) * scale) / fbWidth;
            float topV = 1.0f - (y * scale) / fbHeight;
            float bottomV = 1.0f - ((y + height) * scale) / fbHeight;

            RenderSystem.setShader(ChaosGuiShaderManager::getGuiBlurShader);
            RenderSystem.setShaderTexture(0, snapshot.getColorAttachment());
            GlUniform texelSize = shader.getUniform("BlurTexelSize");
            if (texelSize != null) {
                texelSize.set(1.0f / fbWidth, 1.0f / fbHeight);
            }
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();

            Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
            buffer.vertex(matrix, x, y, 0.0f).texture(leftU, topV).next();
            buffer.vertex(matrix, x, y + height, 0.0f).texture(leftU, bottomV).next();
            buffer.vertex(matrix, x + width, y + height, 0.0f).texture(rightU, bottomV).next();
            buffer.vertex(matrix, x + width, y, 0.0f).texture(rightU, topV).next();
            tessellator.draw();

            RenderSystem.enableCull();
            return true;
        } catch (Throwable throwable) {
            // Never let a HUD blur break rendering; fall back to the plain darkened panel.
            return false;
        }
    }

    private static void ensureSnapshot(int width, int height) {
        if (snapshot == null) {
            snapshot = new SimpleFramebuffer(width, height, false, MinecraftClient.IS_SYSTEM_MAC);
        } else if (snapshot.textureWidth != width || snapshot.textureHeight != height) {
            snapshot.resize(width, height, MinecraftClient.IS_SYSTEM_MAC);
        }
    }
}

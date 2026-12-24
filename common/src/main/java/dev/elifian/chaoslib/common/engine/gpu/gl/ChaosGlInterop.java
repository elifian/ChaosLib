//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.mixin.EffectInstanceProgramAccessor;
import dev.elifian.chaoslib.core.mixin.ShaderInstanceProgramAccessor;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL45;

@ClientOnly
public final class ChaosGlInterop {
    private static final int NO_PROGRAM = -1;
    private static boolean drawsPatches;

    private ChaosGlInterop() {
    }

    public static int drawMode(int mode) {
        return drawsPatches && mode == GL11.GL_TRIANGLES ? GL40.GL_PATCHES : mode;
    }

    public static void forgetBoundPipeline() {
        drawsPatches = false;
    }

    public static void forgetDeletedTexture(int texture) {
        executor().forgetDeletedHostTexture(texture);
    }

    static void setDrawsPatches(boolean patches) {
        if (patches && !drawsPatches) GL40.glPatchParameteri(GL40.GL_PATCH_VERTICES, 3);
        drawsPatches = patches;
    }

    /** Makes vanilla shaders rebind their program after ours; context tests run without mixins and replace it. */
    static Runnable forgetHostProgram = ChaosGlInterop::forgetVanillaProgram;

    static void useProgram(int program) {
        GL20.glUseProgram(program);
        forgetHostProgram.run();
    }

    private static void forgetVanillaProgram() {
        ShaderInstanceProgramAccessor.chaoslib$setLastProgramId(NO_PROGRAM);
        EffectInstanceProgramAccessor.chaoslib$setLastProgramId(NO_PROGRAM);
    }

    public static int id(ChaosGpuResource resource) {
        if (!(resource instanceof ChaosGlResource glResource)) return 0;
        return glResource.id;
    }

    public static ChaosGpuTextureFormat ownedTexture2DFormat(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture glTexture && glTexture.owned && !glTexture.isClosed() && glTexture.target == GL11.GL_TEXTURE_2D && glTexture.source == null ? glTexture.format : null;
    }

    public static int textureLevels(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture glTexture ? glTexture.levels : 1;
    }

    public static ChaosGpuSampler textureSampler(ChaosGpuTexture texture) {
        ChaosGpuSampler sampler = texture instanceof ChaosGlTexture glTexture ? glTexture.appliedSampler : null;
        return sampler != null ? sampler : ChaosGpuSampler.NEAREST_CLAMP.withMipmap(textureLevels(texture) > 1);
    }

    public static boolean isRenderTarget(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture glTexture && !glTexture.renderTargets.isEmpty();
    }

    public static int internalFormat(ChaosGpuTextureFormat format) {
        return ChaosGlTextureFormats.internal(format);
    }

    public static ChaosGpuBuffer textureBufferSource(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture view ? view.source : null;
    }

    public static ChaosGpuTextureBufferFormat textureBufferFormat(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture view ? view.bufferFormat : null;
    }

    public static ChaosGpuPipeline wrapProgram(int program, String label) {
        return new ChaosGlPipeline(executor(), label, new ChaosGlProgram(program, null, GL11.GL_TRIANGLES, false), false, false, null, false);
    }

    public static ChaosGpuTexture wrapTexture(int texture, String label) {
        return executor().foreignTexture(texture, label);
    }

    public static int drawFramebuffer() {
        return GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
    }

    public static int readFramebuffer() {
        return GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
    }

    public static void bindFramebuffer(ChaosGpuRenderTarget target) {
        bindFramebuffer(id(target));
    }

    public static void bindFramebuffer(int framebuffer) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
    }

    public static void bindFramebuffers(int drawFramebuffer, int readFramebuffer) {
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
    }

    public static void blitColor(RenderTarget source, RenderTarget target, boolean linear) {
        bindFramebuffers(target.frameBufferId, source.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, source.width, source.height, 0, 0, target.width, target.height, GL11.GL_COLOR_BUFFER_BIT, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
    }

    public static void useStandardDepth() {
        ChaosGlStateTracker.clipControl(GL20.GL_LOWER_LEFT, GL45.GL_NEGATIVE_ONE_TO_ONE);
        GlStateManager._depthFunc(GL11.GL_LEQUAL);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
    }

    private static ChaosGlExecutor executor() {
        if (ChaosGpu.executor().unwrap() instanceof ChaosGlExecutor executor) return executor;
        throw new IllegalStateException("OpenGL interop requires the OpenGL executor");
    }
}

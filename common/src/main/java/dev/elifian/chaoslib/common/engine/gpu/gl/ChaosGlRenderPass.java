//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuColorAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCommandCounter;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDepthAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLoadAction;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPassDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuStoreAction;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import java.nio.IntBuffer;
import java.util.List;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryStack;

final class ChaosGlRenderPass extends ChaosGlPass implements ChaosGpuRenderPass {
    private static final int NOT_CAPTURED = -1;

    private boolean indirectBound;
    private int initialFramebuffer = NOT_CAPTURED;
    private boolean restoresFramebuffer;
    private ChaosGlRenderTarget boundTarget;
    private int fullscreenVao;
    private boolean isFullscreenVaoBound;
    private boolean retainsVertexInput;
    private final int[] discardedAttachments = new int[ChaosGpuRenderState.MAX_ATTACHMENTS + 1];
    private int discardedCount;
    private ChaosGlRenderTarget transientTarget;
    private final float[] clearColor = new float[4];
    private final int[] clearInteger = new int[4];
    private final float[] clearDepth = new float[1];

    ChaosGlRenderPass(ChaosGlExecutor executor) {
        super(executor);
    }

    ChaosGlRenderPass begin(ChaosGpuRenderPassDescriptor descriptor, ChaosGlFramebuffers framebuffers) {
        begin(descriptor.label());
        ChaosGlRenderTarget target = framebuffers.acquire(descriptor);
        this.transientTarget = target.passKey == null ? target : null;
        setRenderTarget(target);
        boolean invalidates = this.executor.supports(ChaosGpuFeature.ATTACHMENT_INVALIDATE);
        List<ChaosGpuColorAttachment> colors = descriptor.colors();
        ChaosGpuDepthAttachment depth = descriptor.depth();
        int ignoredCount = 0;
        for (int index = 0; index < colors.size(); index++) {
            ChaosGpuColorAttachment color = colors.get(index);
            if (color.load() == ChaosGpuLoadAction.CLEAR) clearColor(index, color, target.colors[index].format);
            else if (color.load() == ChaosGpuLoadAction.DONT_CARE && invalidates) this.discardedAttachments[ignoredCount++] = GL30.GL_COLOR_ATTACHMENT0 + index;
        }
        if (depth != null) {
            if (depth.load() == ChaosGpuLoadAction.CLEAR) clearDepth(depth.depth());
            else if (depth.load() == ChaosGpuLoadAction.DONT_CARE && invalidates) this.discardedAttachments[ignoredCount++] = ChaosGlExecutor.depthAttachment(target.depth);
        }
        if (ignoredCount > 0) invalidate(ignoredCount);
        int discardedCount = 0;
        if (invalidates) {
            for (int index = 0; index < colors.size(); index++) {
                if (colors.get(index).store() == ChaosGpuStoreAction.DONT_CARE) this.discardedAttachments[discardedCount++] = GL30.GL_COLOR_ATTACHMENT0 + index;
            }
            if (depth != null && depth.store() == ChaosGpuStoreAction.DONT_CARE) this.discardedAttachments[discardedCount++] = ChaosGlExecutor.depthAttachment(target.depth);
        }
        this.discardedCount = discardedCount;
        return this;
    }

    private void clearColor(int index, ChaosGpuColorAttachment color, ChaosGpuTextureFormat format) {
        if (format == null || !format.isInteger()) {
            this.clearColor[0] = color.red();
            this.clearColor[1] = color.green();
            this.clearColor[2] = color.blue();
            this.clearColor[3] = color.alpha();
            GL30.glClearBufferfv(GL11.GL_COLOR, index, this.clearColor);
            return;
        }
        this.clearInteger[0] = (int) color.red();
        this.clearInteger[1] = (int) color.green();
        this.clearInteger[2] = (int) color.blue();
        this.clearInteger[3] = (int) color.alpha();
        if (isUnsigned(format)) GL30.glClearBufferuiv(GL11.GL_COLOR, index, this.clearInteger);
        else GL30.glClearBufferiv(GL11.GL_COLOR, index, this.clearInteger);
    }

    private static boolean isUnsigned(ChaosGpuTextureFormat format) {
        return switch (format) {
            case R8UI, R16UI, R32UI, RGBA8UI, RGBA16UI, RGBA32UI -> true;
            default -> false;
        };
    }

    private void clearDepth(float depth) {
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        if (!depthMask) GL11.glDepthMask(true);
        this.clearDepth[0] = depth;
        GL30.glClearBufferfv(GL11.GL_DEPTH, 0, this.clearDepth);
        if (!depthMask) GL11.glDepthMask(false);
    }

    private void invalidate(int count) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer attachments = stack.mallocInt(count);
            attachments.put(this.discardedAttachments, 0, count).flip();
            GL43.glInvalidateFramebuffer(GL30.GL_FRAMEBUFFER, attachments);
        }
    }

    ChaosGlRenderPass begin(String label) {
        start(label);
        this.initialFramebuffer = NOT_CAPTURED;
        this.restoresFramebuffer = true;
        this.boundTarget = null;
        this.retainsVertexInput = false;
        return this;
    }

    @Override
    public void retainRenderTarget() {
        this.restoresFramebuffer = false;
    }

    @Override
    public void retainVertexInput() {
        this.retainsVertexInput = true;
    }

    @Override
    public void setRenderState(ChaosGpuRenderState state) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countRenderStateChange();
        applyRenderState(state);
    }

    @Override
    public void setRenderTarget(ChaosGpuRenderTarget target) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countTargetBind();
        if (this.initialFramebuffer == NOT_CAPTURED && this.restoresFramebuffer) {
            this.initialFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        }
        if (target == null) {
            if (!this.restoresFramebuffer) {
                throw new IllegalStateException("ChaosGpu pass '" + this.label + "' retains its target and has no host framebuffer to rebind");
            }
            this.boundTarget = null;
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.initialFramebuffer);
            return;
        }
        ChaosGlRenderTarget glTarget = (ChaosGlRenderTarget) ChaosGlExecutor.gl(target);
        this.boundTarget = glTarget;
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, glTarget.id);
        setViewport(0, 0, glTarget.width, glTarget.height);
    }

    @Override
    public void restorePipeline() {
        super.restorePipeline();
        ChaosGlRenderTarget target = this.boundTarget;
        if (target == null) return;
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target.id);
        GlStateManager._viewport(0, 0, target.width, target.height);
    }

    @Override
    public void setDrawBuffers(int[] attachments) {
        if (this.boundTarget != null && !this.boundTarget.replaceDrawBuffers(attachments)) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer buffers = stack.mallocInt(attachments.length);
            for (int attachment : attachments) {
                buffers.put(attachment < 0 ? GL11.GL_NONE : GL30.GL_COLOR_ATTACHMENT0 + attachment);
            }
            buffers.flip();
            GL20.glDrawBuffers(buffers);
        }
    }

    @Override
    public void drawFullscreen() {
        bindFullscreenVertexArray();
        countDraw();
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    private void bindFullscreenVertexArray() {
        if (this.isFullscreenVaoBound) return;
        if (this.fullscreenVao == 0) this.fullscreenVao = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(this.fullscreenVao);
        BufferUploader.invalidate();
        this.isFullscreenVaoBound = true;
    }

    void releaseFullscreenVertexArray() {
        if (!this.isFullscreenVaoBound) return;
        this.isFullscreenVaoBound = false;
        GL30.glBindVertexArray(0);
        BufferUploader.invalidate();
    }

    void forgetFullscreenVertexArray() {
        this.isFullscreenVaoBound = false;
    }

    @Override
    public void setVertexInput(ChaosGpuVertexInput input) {
        this.isFullscreenVaoBound = false;
        if (input == null) {
            GL30.glBindVertexArray(0);
            BufferUploader.invalidate();
        } else {
            ChaosGlVertexInput vertexInput = (ChaosGlVertexInput) ChaosGlExecutor.gl(input);
            GL30.glBindVertexArray(vertexInput.id);
        }
    }

    @Override
    public void constantIntegerAttribute(int location, int x, int y) {
        GL20.glDisableVertexAttribArray(location);
        GL30.glVertexAttribI2i(location, x, y);
    }

    @Override
    public void constantIntegerAttribute(int location, int x, int y, int z) {
        GL20.glDisableVertexAttribArray(location);
        GL30.glVertexAttribI3i(location, x, y, z);
    }

    @Override
    public void disableAttribute(int location) {
        GL20.glDisableVertexAttribArray(location);
    }

    @Override
    public void setIndirectBuffer(ChaosGpuBuffer buffer) {
        GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, buffer == null ? 0 : this.executor.use(buffer));
        this.indirectBound = buffer != null;
    }

    @Override
    public void draw(ChaosGpuPrimitive primitive, int first, int count) {
        countDraw();
        GL11.glDrawArrays(ChaosGlInterop.drawMode(ChaosGlExecutor.glPrimitive(primitive)), first, count);
    }

    @Override
    public void drawInstanced(ChaosGpuPrimitive primitive, int first, int count, int instances) {
        countDraw();
        ChaosGlExecutor.drawInstanced(ChaosGlInterop.drawMode(ChaosGlExecutor.glPrimitive(primitive)), first, count, instances);
    }

    @Override
    public void drawIndexedIndirect(long byteOffset) {
        countDraw();
        GL40.glDrawElementsIndirect(ChaosGlInterop.drawMode(GL11.GL_TRIANGLES), GL11.GL_UNSIGNED_INT, byteOffset);
    }

    @Override
    public void multiDrawIndexedIndirect(long byteOffset, int drawCount, int stride) {
        countDraw();
        GL43.glMultiDrawElementsIndirect(ChaosGlInterop.drawMode(GL11.GL_TRIANGLES), GL11.GL_UNSIGNED_INT, byteOffset, drawCount, stride);
    }

    private void countDraw() {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countDraw();
    }

    @Override
    public void rasterizerDiscard(boolean enabled) {
        if (enabled) GL11.glEnable(GL30.GL_RASTERIZER_DISCARD);
        else GL11.glDisable(GL30.GL_RASTERIZER_DISCARD);
    }

    @Override
    public void beginFeedback(ChaosGpuPrimitive primitive) {
        GL30.glBeginTransformFeedback(ChaosGlExecutor.glPrimitive(primitive));
    }

    @Override
    public void endFeedback() {
        GL30.glEndTransformFeedback();
    }

    @Override
    void finish() {
        if (this.discardedCount > 0) {
            invalidate(this.discardedCount);
            this.discardedCount = 0;
        }
        if (!this.retainsVertexInput) releaseFullscreenVertexArray();
        if (this.indirectBound) {
            GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, 0);
            this.indirectBound = false;
        }
        if (this.initialFramebuffer != NOT_CAPTURED) {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.initialFramebuffer);
            this.initialFramebuffer = NOT_CAPTURED;
        }
        this.boundTarget = null;
        if (this.transientTarget != null) {
            this.transientTarget.close();
            this.transientTarget = null;
        }
    }
}

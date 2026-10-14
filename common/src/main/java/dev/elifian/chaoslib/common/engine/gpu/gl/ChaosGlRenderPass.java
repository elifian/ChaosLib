package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCommandCounter;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import java.nio.IntBuffer;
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

    ChaosGlRenderPass(ChaosGlExecutor executor) {
        super(executor);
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
        if (counter != null) {
            counter.countRenderStateChange();
        }
        applyRenderState(state);
    }

    @Override
    public void setRenderTarget(ChaosGpuRenderTarget target) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) {
            counter.countTargetBind();
        }
        if (this.initialFramebuffer == NOT_CAPTURED && this.restoresFramebuffer) {
            this.initialFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        }
        if (target == null) {
            if (!this.restoresFramebuffer) {
                throw new IllegalStateException("ChaosGpu pass '" + this.label
                        + "' retains its target and has no host framebuffer to rebind");
            }
            this.boundTarget = null;
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.initialFramebuffer);
            return;
        }
        ChaosGlRenderTarget glTarget = (ChaosGlRenderTarget) ChaosGlExecutor.gl(target);
        this.executor.touch(glTarget);
        this.boundTarget = glTarget;
        if (GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != glTarget.id
                || GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) != glTarget.id) {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, glTarget.id);
        }
        setViewport(0, 0, glTarget.width, glTarget.height);
    }

    @Override
    public void restorePipeline() {
        super.restorePipeline();
        ChaosGlRenderTarget target = this.boundTarget;
        if (target != null && GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != target.id) {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target.id);
            GlStateManager._viewport(0, 0, target.width, target.height);
        }
    }

    @Override
    public void setDrawBuffers(int[] attachments) {
        if (this.boundTarget != null && !this.boundTarget.replaceDrawBuffers(attachments)) {
            return;
        }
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
        if (!this.isFullscreenVaoBound) {
            if (this.fullscreenVao == 0) {
                this.fullscreenVao = GL30.glGenVertexArrays();
            }
            GL30.glBindVertexArray(this.fullscreenVao);
            BufferUploader.invalidate();
            this.isFullscreenVaoBound = true;
        }
        countDraw();
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    void releaseFullscreenVertexArray() {
        if (!this.isFullscreenVaoBound) {
            return;
        }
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
            this.executor.touch(vertexInput);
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
        ChaosGlExecutor.drawInstanced(ChaosGlInterop.drawMode(ChaosGlExecutor.glPrimitive(primitive)), first, count,
                instances);
    }

    @Override
    public void drawIndexedIndirect(long byteOffset) {
        countDraw();
        GL40.glDrawElementsIndirect(ChaosGlInterop.drawMode(GL11.GL_TRIANGLES), GL11.GL_UNSIGNED_INT, byteOffset);
    }

    @Override
    public void multiDrawIndexedIndirect(long byteOffset, int drawCount, int stride) {
        countDraw();
        GL43.glMultiDrawElementsIndirect(ChaosGlInterop.drawMode(GL11.GL_TRIANGLES), GL11.GL_UNSIGNED_INT, byteOffset,
                drawCount, stride);
    }

    private void countDraw() {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) {
            counter.countDraw();
        }
    }

    @Override
    public void rasterizerDiscard(boolean enabled) {
        if (enabled) {
            GL11.glEnable(GL30.GL_RASTERIZER_DISCARD);
        } else {
            GL11.glDisable(GL30.GL_RASTERIZER_DISCARD);
        }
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
        if (!this.retainsVertexInput) {
            releaseFullscreenVertexArray();
        }
        if (this.indirectBound) {
            GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, 0);
            this.indirectBound = false;
        }
        if (this.initialFramebuffer != NOT_CAPTURED) {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.initialFramebuffer);
            this.initialFramebuffer = NOT_CAPTURED;
        }
        this.boundTarget = null;
    }
}

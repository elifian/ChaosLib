//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBlend;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCommandCounter;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCompare;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDebugExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.gpu.debug.ChaosGlDebug;
import java.nio.FloatBuffer;
import org.joml.Matrix4fc;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryStack;

abstract class ChaosGlPass implements ChaosGpuPass {
    private static final boolean CHECKS_ERRORS_PER_PASS = ChaosGpuDebugExecutor.isEnabled();

    final ChaosGlExecutor executor;
    String label;
    boolean open;
    private ChaosGlPipeline boundPipeline;
    private boolean hasSetViewport;

    ChaosGlPass(ChaosGlExecutor executor) {
        this.executor = executor;
    }

    void start(String label) {
        if (this.open) {
            throw new IllegalStateException("ChaosGpu pass '" + this.label + "' is still open while beginning '" + label + "'");
        }
        this.label = label;
        this.open = true;
        this.boundPipeline = null;
        this.hasSetViewport = false;
    }

    /** The host's own render types run inside a pass and set the viewport too, so the live one decides what to skip. */
    void setViewport(int x, int y, int width, int height) {
        if (this.hasSetViewport && x == ChaosGlStateTracker.viewportX() && y == ChaosGlStateTracker.viewportY() && width == ChaosGlStateTracker.viewportWidth() && height == ChaosGlStateTracker.viewportHeight()) return;
        this.hasSetViewport = true;
        RenderSystem.viewport(x, y, width, height);
    }

    @Override
    public void setPipeline(ChaosGpuPipeline pipeline) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countPipelineBind();
        if (pipeline == null) {
            this.boundPipeline = null;
            ChaosGlInterop.useProgram(0);
            ChaosGlInterop.setDrawsPatches(false);
            return;
        }
        ChaosGlPipeline glPipeline = (ChaosGlPipeline) ChaosGlExecutor.gl(pipeline);
        this.boundPipeline = glPipeline;
        glPipeline.program.needsFirstDraw = false;
        ChaosGlInterop.useProgram(glPipeline.id);
        ChaosGlInterop.setDrawsPatches(glPipeline.tessellated);
        if (glPipeline.renderState != null) applyRenderState(glPipeline.renderState);
    }

    @Override
    public void restorePipeline() {
        ChaosGlPipeline pipeline = this.boundPipeline;
        if (pipeline == null) return;
        ChaosGlInterop.useProgram(pipeline.id);
        ChaosGlInterop.setDrawsPatches(pipeline.tessellated);
    }

    void applyRenderState(ChaosGpuRenderState state) {
        int attachmentCount = this.executor.maxDrawBuffers();
        if (state.has(ChaosGpuRenderState.CULL)) RenderSystem.enableCull();
        if (state.has(ChaosGpuRenderState.CULL_MODE)) {
            switch (state.cullMode()) {
                case NONE -> RenderSystem.disableCull();
                case BACK -> {
                    RenderSystem.enableCull();
                    ChaosGlStateTracker.cullFace(GL11.GL_BACK);
                }
                case FRONT -> {
                    RenderSystem.enableCull();
                    ChaosGlStateTracker.cullFace(GL11.GL_FRONT);
                }
            }
        }
        if (state.has(ChaosGpuRenderState.COLOR_WRITE)) {
            boolean enabled = state.colorWriteEnabled();
            RenderSystem.colorMask(enabled, enabled, enabled, enabled);
        }
        if (state.has(ChaosGpuRenderState.COLOR_MASKS)) {
            for (int attachment = 0; attachment < attachmentCount; attachment++) {
                int channels = state.colorMask(attachment);
                GL30.glColorMaski(attachment, (channels & 1) != 0, (channels & 2) != 0, (channels & 4) != 0, (channels & 8) != 0);
            }
        }
        if (state.has(ChaosGpuRenderState.DEPTH_WRITE)) RenderSystem.depthMask(state.depthWriteEnabled());
        if (state.has(ChaosGpuRenderState.DEPTH_TEST_LEQUAL)) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        }
        if (state.has(ChaosGpuRenderState.DEPTH_TEST)) {
            ChaosGpuCompare compare = state.depthCompare();
            if (compare == ChaosGpuCompare.ALWAYS && !(state.has(ChaosGpuRenderState.DEPTH_WRITE) && state.depthWriteEnabled())) {
                RenderSystem.disableDepthTest();
            } else {
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(glCompare(compare));
            }
        }
        if (state.has(ChaosGpuRenderState.BLEND)) applyBlend(state, attachmentCount);
        if (state.has(ChaosGpuRenderState.POLYGON_OFFSET)) {
            if (state.offsetFactor() == 0.0f && state.offsetUnits() == 0.0f) {
                RenderSystem.polygonOffset(0.0f, 0.0f);
                RenderSystem.disablePolygonOffset();
            } else {
                RenderSystem.enablePolygonOffset();
                RenderSystem.polygonOffset(state.offsetFactor(), state.offsetUnits());
            }
        }
        if (state.has(ChaosGpuRenderState.VIEWPORT)) {
            setViewport(state.viewportX(), state.viewportY(), state.viewportWidth(), state.viewportHeight());
        }
        if (state.has(ChaosGpuRenderState.SCISSOR)) {
            if (state.scissorEnabled()) {
                RenderSystem.enableScissor(state.scissorX(), state.scissorY(), state.scissorWidth(), state.scissorHeight());
            } else {
                RenderSystem.disableScissor();
            }
        }
    }

    private static void applyBlend(ChaosGpuRenderState state, int attachmentCount) {
        ChaosGpuBlend blend = state.blend();
        if (!state.hasAttachmentBlends()) {
            ChaosGlStateTracker.dropIndexedBlends();
            if (!blend.enabled()) {
                RenderSystem.disableBlend();
                return;
            }
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(glFactor(blend.srcRgb()), glFactor(blend.dstRgb()), glFactor(blend.srcAlpha()), glFactor(blend.dstAlpha()));
            return;
        }
        RenderSystem.enableBlend();
        ChaosGlStateTracker.indexedBlendsSet();
        for (int attachment = 0; attachment < attachmentCount; attachment++) {
            ChaosGpuBlend attachmentBlend = state.blend(attachment);
            if (!attachmentBlend.enabled()) {
                GL30.glDisablei(GL11.GL_BLEND, attachment);
            } else {
                GL30.glEnablei(GL11.GL_BLEND, attachment);
                GL40.glBlendFuncSeparatei(attachment, glFactor(attachmentBlend.srcRgb()), glFactor(attachmentBlend.dstRgb()), glFactor(attachmentBlend.srcAlpha()), glFactor(attachmentBlend.dstAlpha()));
            }
        }
    }

    static int glCompare(ChaosGpuCompare compare) {
        return switch (compare) {
            case NEVER -> GL11.GL_NEVER;
            case LESS -> GL11.GL_LESS;
            case EQUAL -> GL11.GL_EQUAL;
            case LESS_EQUAL -> GL11.GL_LEQUAL;
            case GREATER -> GL11.GL_GREATER;
            case NOT_EQUAL -> GL11.GL_NOTEQUAL;
            case GREATER_EQUAL -> GL11.GL_GEQUAL;
            case ALWAYS -> GL11.GL_ALWAYS;
        };
    }

    static int glFactor(ChaosGpuBlend.Factor factor) {
        return switch (factor) {
            case ZERO -> GL11.GL_ZERO;
            case ONE -> GL11.GL_ONE;
            case SRC_COLOR -> GL11.GL_SRC_COLOR;
            case ONE_MINUS_SRC_COLOR -> GL11.GL_ONE_MINUS_SRC_COLOR;
            case DST_COLOR -> GL11.GL_DST_COLOR;
            case ONE_MINUS_DST_COLOR -> GL11.GL_ONE_MINUS_DST_COLOR;
            case SRC_ALPHA -> GL11.GL_SRC_ALPHA;
            case ONE_MINUS_SRC_ALPHA -> GL11.GL_ONE_MINUS_SRC_ALPHA;
            case DST_ALPHA -> GL11.GL_DST_ALPHA;
            case ONE_MINUS_DST_ALPHA -> GL11.GL_ONE_MINUS_DST_ALPHA;
            case SRC_ALPHA_SATURATE -> GL11.GL_SRC_ALPHA_SATURATE;
        };
    }

    @Override
    public void bind(ChaosGpuBindings bindings) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countResourceBinds(bindings.size());
        applyBindings(this.executor, bindings);
    }

    static void applyBindings(ChaosGlExecutor executor, ChaosGpuBindings bindings) {
        int previousUnit = -1;
        for (int index = 0; index < bindings.size(); index++) {
            int slot = bindings.slot(index);
            ChaosGpuResource resource = bindings.resource(index);
            int id = ChaosGlExecutor.id(resource);
            switch (bindings.kind(index)) {
                case STORAGE -> GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, slot, id);
                case UNIFORM -> executor.bindUniformBuffer(slot, id);
                case FEEDBACK -> GL30.glBindBufferBase(GL30.GL_TRANSFORM_FEEDBACK_BUFFER, slot, id);
                case IMAGE -> GL42.glBindImageTexture(slot, id, bindings.level(index), isLayered(resource), 0, bindings.write(index) ? GL42.GL_WRITE_ONLY : GL42.GL_READ_ONLY, ChaosGlExecutor.glTextureFormat(bindings.format(index)));
                case TEXTURE_BUFFER -> previousUnit = bindRawTexture(executor, previousUnit, slot, ChaosGlExecutor.RAW_TEXTURE_BUFFER, GL31.GL_TEXTURE_BUFFER, id);
                case TEXTURE_1D -> previousUnit = bindRawTexture(executor, previousUnit, slot, ChaosGlExecutor.RAW_TEXTURE_1D, GL11.GL_TEXTURE_1D, id);
                case TEXTURE_2D -> {
                    if (slot < ChaosGlExecutor.CACHED_TEXTURE_UNITS) {
                        if (previousUnit < 0) previousUnit = ChaosGlExecutor.activeUnit();
                        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + slot);
                        bindHostTexture2D(id);
                    } else {
                        previousUnit = bindRawTexture(executor, previousUnit, slot, ChaosGlExecutor.RAW_TEXTURE_2D, GL11.GL_TEXTURE_2D, id);
                    }
                }
                case TEXTURE_3D -> previousUnit = bindRawTexture(executor, previousUnit, slot, ChaosGlExecutor.RAW_TEXTURE_3D, GL12.GL_TEXTURE_3D, id);
                case TEXTURE_2D_ARRAY -> previousUnit = bindRawTexture(executor, previousUnit, slot, ChaosGlExecutor.RAW_TEXTURE_2D_ARRAY, GL30.GL_TEXTURE_2D_ARRAY, id);
                case TEXTURE_CUBE -> previousUnit = bindRawTexture(executor, previousUnit, slot, ChaosGlExecutor.RAW_TEXTURE_CUBE, GL13.GL_TEXTURE_CUBE_MAP, id);
                case SAMPLER -> executor.bindSampler(slot, id);
            }
        }
        if (previousUnit >= 0) RenderSystem.activeTexture(GL13.GL_TEXTURE0 + previousUnit);
    }

    /** Arrays, cubes and 3D textures bind every layer, so image2DArray, imageCube and image3D see the whole texture. */
    private static boolean isLayered(ChaosGpuResource resource) {
        if (!(resource instanceof ChaosGlTexture texture)) return false;
        return texture.target == GL30.GL_TEXTURE_2D_ARRAY || texture.target == GL13.GL_TEXTURE_CUBE_MAP || texture.target == GL12.GL_TEXTURE_3D;
    }

    private static void bindHostTexture2D(int id) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        GlStateManager._bindTexture(id);
    }

    private static int bindRawTexture(ChaosGlExecutor executor, int previousUnit, int slot, int kind, int target, int id) {
        if (executor.isRawTextureBound(slot, kind, id)) return previousUnit;
        int savedUnit = previousUnit < 0 ? ChaosGlExecutor.activeUnit() : previousUnit;
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + slot);
        GL11.glBindTexture(target, id);
        executor.rememberRawTexture(slot, kind, id);
        return savedUnit;
    }

    @Override
    public void uniformInt(int slot, int value) {
        GL20.glUniform1i(slot, value);
    }

    @Override
    public void uniformInt2(int slot, int x, int y) {
        GL20.glUniform2i(slot, x, y);
    }

    @Override
    public void uniformInt3(int slot, int x, int y, int z) {
        GL20.glUniform3i(slot, x, y, z);
    }

    @Override
    public void uniformFloat(int slot, float value) {
        GL20.glUniform1f(slot, value);
    }

    @Override
    public void uniformFloat2(int slot, float x, float y) {
        GL20.glUniform2f(slot, x, y);
    }

    @Override
    public void uniformFloat3(int slot, float x, float y, float z) {
        GL20.glUniform3f(slot, x, y, z);
    }

    @Override
    public void uniformFloat4(int slot, float x, float y, float z, float w) {
        GL20.glUniform4f(slot, x, y, z, w);
    }

    @Override
    public void uniformFloat4Array(int slot, FloatBuffer values) {
        GL20.glUniform4fv(slot, values);
    }

    @Override
    public void uniformMatrix4(int slot, Matrix4fc matrix) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GL20.glUniformMatrix4fv(slot, false, matrix.get(stack.mallocFloat(16)));
        }
    }

    @Override
    public void uniformMatrix4(int slot, FloatBuffer matrix) {
        GL20.glUniformMatrix4fv(slot, false, matrix);
    }

    @Override
    public void uniformBlock(String name, int binding, ChaosGpuBuffer buffer, long offset, long size) {
        ChaosGlPipeline pipeline = this.boundPipeline;
        if (pipeline != null) {
            pipeline.bindUniformBlock(name, binding);
        } else {
            int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            int index = GL31.glGetUniformBlockIndex(program, name);
            if (index != GL31.GL_INVALID_INDEX) GL31.glUniformBlockBinding(program, index, binding);
        }
        int handle = buffer == null ? 0 : this.executor.use(buffer);
        if (handle != 0 && size > 0) this.executor.bindUniformBuffer(binding, handle, offset, size);
        else this.executor.bindUniformBuffer(binding, handle);
    }

    @Override
    public void barrier(int barriers) {
        this.executor.barrier(barriers);
    }

    @Override
    public void close() {
        if (!this.open) return;
        finish();
        ChaosGlStateTracker.dropIndexedBlends();
        this.executor.releaseSamplers();
        this.open = false;
        if (this.boundPipeline != null && this.boundPipeline.tessellated) ChaosGlInterop.setDrawsPatches(false);
        if (CHECKS_ERRORS_PER_PASS) ChaosGlDebug.check(this.label);
    }

    void finish() {
    }
}

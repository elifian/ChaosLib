package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAttributeType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCommandCounter;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDepthTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPendingPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTimer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexAttribute;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.ARBDrawInstanced;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.ARBTextureBufferObject;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.opengl.GLCapabilities;

@ClientOnly
public final class ChaosGlExecutor implements ChaosGpuExecutor {
    static final int CACHED_TEXTURE_UNITS = 12;
    private static final int UNKNOWN_COUNTER_BITS = -1;
    private static final int UNIFORM_BUFFER_SLOTS = 16;
    private static final int RAW_TEXTURE_UNITS = 32;
    static final int RAW_TEXTURE_BUFFER = 0;
    static final int RAW_TEXTURE_1D = 1;
    static final int RAW_TEXTURE_2D = 2;
    static final int RAW_TEXTURE_3D = 3;
    private static final int RAW_TEXTURE_KINDS = 4;

    final ChaosGlDeletionQueue deletions = new ChaosGlDeletionQueue();
    private final Int2ObjectOpenHashMap<ChaosGlTexture> foreignTextures = new Int2ObjectOpenHashMap<>();
    private final ChaosGlRenderPass renderPass = new ChaosGlRenderPass(this);
    private final ChaosGlComputePass computePass = new ChaosGlComputePass(this);
    private final ChaosGlHostGlobals hostGlobals = new ChaosGlHostGlobals(this);
    private final Map<ChaosGpuTextureFormat, Boolean> colorRenderableFormats =
            new EnumMap<>(ChaosGpuTextureFormat.class);
    private final ChaosGlProgramCache programCache = new ChaosGlProgramCache();
    ChaosGpuCommandCounter commandCounter;
    private final int[] boundRawTextures = new int[RAW_TEXTURE_UNITS * RAW_TEXTURE_KINDS];
    private final int[] boundUniformBuffers = new int[UNIFORM_BUFFER_SLOTS];
    private final float[] clearValues = new float[4];
    private final float[] clearDepthValue = new float[1];
    private int timestampCounterBits = UNKNOWN_COUNTER_BITS;
    private int blitRead;
    private int blitDraw;
    private int maxTextureSize;
    private int maxDrawBuffers;
    private Boolean hasDirectStateAccess;
    private Boolean hasObjectLabels;
    private Consumer<ChaosGpuResource> externalUse;

    @Override
    public String name() {
        return "opengl";
    }

    @Override
    public boolean supports(ChaosGpuFeature feature) {
        GLCapabilities caps = GL.getCapabilities();
        return switch (feature) {
            case TEXTURE_BUFFER -> caps.OpenGL31 || caps.GL_ARB_texture_buffer_object;
            case INSTANCED_DRAW -> caps.OpenGL31 || caps.GL_ARB_draw_instanced;
            case INSTANCED_ARRAYS -> caps.OpenGL33 || caps.GL_ARB_instanced_arrays;
            case TRANSFORM_FEEDBACK -> caps.OpenGL31;
            case GLSL_150 -> caps.OpenGL32;
            case GLSL_330 -> caps.OpenGL33;
            case GLSL_430 -> caps.OpenGL43;
            case UNIFORM_BUFFER -> caps.OpenGL31 || caps.GL_ARB_uniform_buffer_object;
            case SHADER_STORAGE -> caps.OpenGL43 || caps.GL_ARB_shader_storage_buffer_object;
            case SHADER_IMAGE -> caps.OpenGL42 || caps.GL_ARB_shader_image_load_store;
            case COMPUTE -> caps.OpenGL43 || (caps.GL_ARB_compute_shader && caps.GL_ARB_shader_storage_buffer_object);
            case PER_ATTACHMENT_BLEND -> caps.OpenGL40 || caps.GL_ARB_draw_buffers_blend;
            case TESSELLATION -> caps.OpenGL40 || caps.GL_ARB_tessellation_shader;
            case FLOAT_RENDER_TARGET -> caps.OpenGL30;
            case MEMORY_BARRIER -> caps.OpenGL42;
            case MULTI_DRAW_INDIRECT -> caps.OpenGL43 && caps.GL_ARB_compute_shader
                    && caps.GL_ARB_shader_storage_buffer_object && caps.GL_ARB_multi_draw_indirect;
            case TIMER_QUERY -> (caps.OpenGL33 || caps.GL_ARB_timer_query) && timestampCounterBits() > 0;
        };
    }

    private int timestampCounterBits() {
        if (this.timestampCounterBits == UNKNOWN_COUNTER_BITS) {
            this.timestampCounterBits = GL15.glGetQueryi(GL33.GL_TIMESTAMP, GL15.GL_QUERY_COUNTER_BITS);
        }
        return this.timestampCounterBits;
    }

    private void labelObject(int identifier, int id, String label) {
        if (this.hasObjectLabels == null) {
            GLCapabilities caps = GL.getCapabilities();
            this.hasObjectLabels = caps.OpenGL43 || caps.GL_KHR_debug;
        }
        if (this.hasObjectLabels) {
            GL43.glObjectLabel(identifier, id, label);
        }
    }

    @Override
    public String vendor() {
        return glString(GL11.GL_VENDOR);
    }

    @Override
    public String renderer() {
        return glString(GL11.GL_RENDERER);
    }

    @Override
    public String version() {
        return glString(GL11.GL_VERSION);
    }

    @Override
    public int maxVertexTextureUnits() {
        return Math.min(GL11.glGetInteger(GL20.GL_MAX_TEXTURE_IMAGE_UNITS),
                GL11.glGetInteger(GL20.GL_MAX_VERTEX_TEXTURE_IMAGE_UNITS));
    }

    @Override
    public int maxTextureSize() {
        if (this.maxTextureSize == 0) {
            this.maxTextureSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        }
        return this.maxTextureSize;
    }

    int maxDrawBuffers() {
        if (this.maxDrawBuffers == 0) {
            this.maxDrawBuffers = Math.min(GL11.glGetInteger(GL20.GL_MAX_DRAW_BUFFERS),
                    ChaosGpuRenderState.MAX_ATTACHMENTS);
        }
        return this.maxDrawBuffers;
    }

    @Override
    public boolean isColorRenderable(ChaosGpuTextureFormat format) {
        if (format.isDepth()) {
            return false;
        }
        return this.colorRenderableFormats.computeIfAbsent(format, ChaosGlExecutor::probeColorRenderable);
    }

    private static boolean probeColorRenderable(ChaosGpuTextureFormat format) {
        ChaosGlDebug.check("ChaosGlExecutor.isColorRenderable.before");
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int previousFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, ChaosGlTextureFormats.internal(format), 1, 1, 0,
                ChaosGlTextureFormats.pixelFormat(format), ChaosGlTextureFormats.pixelType(format), (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        int framebuffer = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture,
                0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousFramebuffer);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
        GL30.glDeleteFramebuffers(framebuffer);
        GL11.glDeleteTextures(texture);
        boolean hadErrors = discardProbeErrors();
        return status == GL30.GL_FRAMEBUFFER_COMPLETE && !hadErrors;
    }

    private static boolean discardProbeErrors() {
        boolean hadErrors = false;
        while (GL11.glGetError() != GL11.GL_NO_ERROR) {
            hadErrors = true;
        }
        return hadErrors;
    }

    @Override
    public ChaosGpuBuffer createBuffer(String label, long bytes, ChaosGpuBufferUsage usage) {
        int id = GL15.glGenBuffers();
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, id);
        GL15.glBufferData(GL31.GL_COPY_WRITE_BUFFER, bytes, glUsage(usage));
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
        labelObject(GL43.GL_BUFFER, id, label);
        ChaosGlDebug.check("ChaosGlExecutor.createBuffer." + label);
        return new ChaosGlBuffer(this, label, id, bytes, usage);
    }

    @Override
    public ChaosGpuBuffer createBuffer(String label, ByteBuffer data, ChaosGpuBufferUsage usage) {
        int id = GL15.glGenBuffers();
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, id);
        GL15.glBufferData(GL31.GL_COPY_WRITE_BUFFER, data, glUsage(usage));
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
        labelObject(GL43.GL_BUFFER, id, label);
        ChaosGlDebug.check("ChaosGlExecutor.createBuffer." + label);
        return new ChaosGlBuffer(this, label, id, data.remaining(), usage);
    }

    @Override
    public boolean resizeBuffer(ChaosGpuBuffer buffer, long bytes, long preservedBytes) {
        ChaosGlBuffer target = gl(buffer);
        ChaosGlDebug.check("ChaosGlExecutor.resizeBuffer.before." + target.label);
        int replacement = GL15.glGenBuffers();
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, replacement);
        GL15.glBufferData(GL31.GL_COPY_WRITE_BUFFER, bytes, glUsage(target.usage));
        if (ChaosGlDebug.failIfErrored("ChaosGlExecutor.resizeBuffer." + target.label)) {
            GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
            GL15.glDeleteBuffers(replacement);
            return false;
        }
        moveStorage(target, replacement, bytes, preservedBytes);
        ChaosGlDebug.check("ChaosGlExecutor.resizeBuffer.copy." + target.label);
        return true;
    }

    public void adoptBufferStorage(ChaosGpuBuffer buffer, int replacement, long bytes, long preservedBytes) {
        ChaosGlBuffer target = gl(buffer);
        labelObject(GL43.GL_BUFFER, replacement, target.label);
        moveStorage(target, replacement, bytes, preservedBytes);
        ChaosGlDebug.check("ChaosGlExecutor.adoptBufferStorage." + target.label);
    }

    public void onExternalUse(Consumer<ChaosGpuResource> listener) {
        this.externalUse = listener;
    }

    public void setExternal(ChaosGpuResource resource, boolean external) {
        gl(resource).external = external;
    }

    public void ownTextureStorage(ChaosGpuTexture texture) {
        ChaosGlTexture target = (ChaosGlTexture) gl(texture);
        int replacement = GL45C.glCreateTextures(target.target);
        GL45C.glTextureStorage2D(replacement, target.levels, ChaosGlTextureFormats.internal(target.format),
                target.width, target.height);
        adoptTextureStorage(texture, replacement);
    }

    public void adoptTextureStorage(ChaosGpuTexture texture, int replacement) {
        ChaosGlTexture target = (ChaosGlTexture) gl(texture);
        touch(target);
        labelObject(GL11.GL_TEXTURE, replacement, target.label);
        for (int level = 0; level < target.levels; level++) {
            GL43.glCopyImageSubData(target.id, target.target, level, 0, 0, 0, replacement, target.target, level,
                    0, 0, 0, Math.max(1, target.width >> level), Math.max(1, target.height >> level), 1);
        }
        this.deletions.enqueue(ChaosGlDeletionQueue.Kind.TEXTURE, target.id);
        target.id = replacement;
        ChaosGpuSampler sampler = target.appliedSampler;
        target.appliedSampler = null;
        setSampler(target, sampler != null ? sampler : ChaosGpuSampler.NEAREST_CLAMP.withMipmap(target.levels > 1));
        for (ChaosGlRenderTarget renderTarget : target.renderTargets) {
            for (int index = 0; index < renderTarget.colors.length; index++) {
                if (renderTarget.colors[index] == target) {
                    GL45C.glNamedFramebufferTexture(renderTarget.id, GL30.GL_COLOR_ATTACHMENT0 + index, target.id, 0);
                }
            }
            if (renderTarget.depth == target) {
                GL45C.glNamedFramebufferTexture(renderTarget.id, depthAttachment(target), target.id, 0);
            }
        }
        forgetCachedBindings();
        ChaosGlDebug.check("ChaosGlExecutor.adoptTextureStorage." + target.label);
    }

    int use(ChaosGpuBuffer buffer) {
        ChaosGlBuffer target = gl(buffer);
        touch(target);
        return target.id;
    }

    void touch(ChaosGlResource resource) {
        if (resource == null || this.externalUse == null) {
            return;
        }
        if (resource.external) {
            this.externalUse.accept(resource);
        }
        if (resource instanceof ChaosGlTexture view && view.source != null) {
            touch(view.source);
        }
    }

    void touch(ChaosGlRenderTarget target) {
        if (this.externalUse == null) {
            return;
        }
        for (ChaosGlTexture color : target.colors) {
            touch(color);
        }
        touch(target.depth);
    }

    void touch(ChaosGlVertexInput input) {
        if (this.externalUse == null) {
            return;
        }
        for (ChaosGpuVertexAttribute attribute : input.descriptor.attributes()) {
            touch((ChaosGlBuffer) attribute.buffer());
        }
        touch((ChaosGlBuffer) input.descriptor.indexBuffer());
    }

    private void moveStorage(ChaosGlBuffer target, int replacement, long bytes, long preservedBytes) {
        touch(target);
        long copied = Math.min(preservedBytes, Math.min(bytes, target.size));
        if (copied > 0L) {
            GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, target.id);
            GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, replacement);
            GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER, 0L, 0L, copied);
            GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
        }
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
        this.deletions.enqueue(ChaosGlDeletionQueue.Kind.BUFFER, target.id);
        target.id = replacement;
        target.size = bytes;
        for (ChaosGlResource dependent : List.copyOf(target.dependents)) {
            if (dependent instanceof ChaosGlTexture view) {
                attachTextureBuffer(view, target, view.bufferFormat);
            } else if (dependent instanceof ChaosGlVertexInput input) {
                specifyVertexInput(input);
            }
        }
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, ByteBuffer data) {
        if (hasDirectStateAccess()) {
            GL45C.glNamedBufferSubData(use(buffer), byteOffset, data);
            return;
        }
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, use(buffer));
        GL15.glBufferSubData(GL31.GL_COPY_WRITE_BUFFER, byteOffset, data);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, IntBuffer data) {
        if (hasDirectStateAccess()) {
            GL45C.glNamedBufferSubData(use(buffer), byteOffset, data);
            return;
        }
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, use(buffer));
        GL15.glBufferSubData(GL31.GL_COPY_WRITE_BUFFER, byteOffset, data);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, FloatBuffer data) {
        if (hasDirectStateAccess()) {
            GL45C.glNamedBufferSubData(use(buffer), byteOffset, data);
            return;
        }
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, use(buffer));
        GL15.glBufferSubData(GL31.GL_COPY_WRITE_BUFFER, byteOffset, data);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    @Override
    public void readBuffer(ChaosGpuBuffer buffer, long byteOffset, ByteBuffer destination) {
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, use(buffer));
        GL15.glGetBufferSubData(GL31.GL_COPY_READ_BUFFER, byteOffset, destination);
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
    }

    @Override
    public void readBuffer(ChaosGpuBuffer buffer, long byteOffset, IntBuffer destination) {
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, use(buffer));
        GL15.glGetBufferSubData(GL31.GL_COPY_READ_BUFFER, byteOffset, destination);
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
    }

    @Override
    public void readBuffer(ChaosGpuBuffer buffer, long byteOffset, FloatBuffer destination) {
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, use(buffer));
        GL15.glGetBufferSubData(GL31.GL_COPY_READ_BUFFER, byteOffset, destination);
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
    }

    @Override
    public void copyBuffer(ChaosGpuBuffer source, ChaosGpuBuffer target, long sourceOffset, long targetOffset,
            long bytes) {
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, use(source));
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, use(target));
        GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER, sourceOffset, targetOffset,
                bytes);
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    @Override
    public void clearBuffer(ChaosGpuBuffer buffer) {
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, use(buffer));
        GL43.glClearBufferData(GL31.GL_COPY_WRITE_BUFFER, GL30.GL_R32UI, GL30.GL_RED_INTEGER,
                GL11.GL_UNSIGNED_INT, (IntBuffer) null);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    @Override
    public ChaosGpuTexture createTextureBuffer(String label, ChaosGpuBuffer buffer,
            ChaosGpuTextureBufferFormat format) {
        ChaosGlTexture texture = new ChaosGlTexture(this, label, GL11.glGenTextures(), 0, 0, true);
        retargetTextureBuffer(texture, buffer, format);
        return texture;
    }

    @Override
    public void retargetTextureBuffer(ChaosGpuTexture texture, ChaosGpuBuffer buffer,
            ChaosGpuTextureBufferFormat format) {
        ChaosGlTexture view = (ChaosGlTexture) gl(texture);
        if (view.source != null) {
            view.source.dependents.remove(view);
        }
        ChaosGlBuffer source = buffer == null ? null : gl(buffer);
        view.source = source;
        view.bufferFormat = format;
        if (source != null) {
            source.dependents.add(view);
        }
        attachTextureBuffer(view, source, format);
    }

    private static void attachTextureBuffer(ChaosGlTexture view, ChaosGlBuffer source,
            ChaosGpuTextureBufferFormat format) {
        int previousUnit = activeUnit();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, view.id);
        int bufferId = source == null ? 0 : source.id;
        if (GL.getCapabilities().OpenGL31) {
            GL31.glTexBuffer(GL31.GL_TEXTURE_BUFFER, glFormat(format), bufferId);
        } else {
            ARBTextureBufferObject.glTexBufferARB(ARBTextureBufferObject.GL_TEXTURE_BUFFER_ARB, glFormat(format),
                    bufferId);
        }
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, 0);
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + previousUnit);
    }

    @Override
    public ChaosGpuTexture createTexture1D(String label, ChaosGpuTextureFormat format, int width) {
        int id = GL11.glGenTextures();
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_1D);
        GL11.glBindTexture(GL11.GL_TEXTURE_1D, id);
        int internal = ChaosGlTextureFormats.internal(format);
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL42 || caps.GL_ARB_texture_storage) {
            GL42.glTexStorage1D(GL11.GL_TEXTURE_1D, 1, internal, width);
        } else {
            GL11.glTexImage1D(GL11.GL_TEXTURE_1D, 0, internal, width, 0, ChaosGlTextureFormats.pixelFormat(format),
                    ChaosGlTextureFormats.pixelType(format), (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_1D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_1D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_1D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_1D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_1D, previous);
        labelObject(GL11.GL_TEXTURE, id, label);
        ChaosGlDebug.check("ChaosGlExecutor.createTexture1D." + label);
        ChaosGlTexture texture = new ChaosGlTexture(this, label, id, width, 1, true);
        texture.target = GL11.GL_TEXTURE_1D;
        texture.format = format;
        return texture;
    }

    @Override
    public ChaosGpuTexture createTexture2D(String label, ChaosGpuTextureFormat format, int width, int height,
            int levels) {
        int id = GL11.glGenTextures();
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        int internal = ChaosGlTextureFormats.internal(format);
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL42 || caps.GL_ARB_texture_storage) {
            GL42.glTexStorage2D(GL11.GL_TEXTURE_2D, levels, internal, width, height);
        } else {
            int pixelFormat = ChaosGlTextureFormats.pixelFormat(format);
            int pixelType = ChaosGlTextureFormats.pixelType(format);
            for (int level = 0; level < levels; level++) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, internal, Math.max(1, width >> level),
                        Math.max(1, height >> level), 0, pixelFormat, pixelType, (ByteBuffer) null);
            }
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels - 1);
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER,
                levels > 1 ? GL11.GL_NEAREST_MIPMAP_NEAREST : GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        labelObject(GL11.GL_TEXTURE, id, label);
        ChaosGlDebug.check("ChaosGlExecutor.createTexture2D." + label);
        ChaosGlTexture texture = new ChaosGlTexture(this, label, id, width, height, true);
        texture.format = format;
        texture.levels = levels;
        return texture;
    }

    @Override
    public ChaosGpuTexture createTexture3D(String label, ChaosGpuTextureFormat format, int width, int height,
            int depth) {
        int id = GL11.glGenTextures();
        int previous = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
        int internal = ChaosGlTextureFormats.internal(format);
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL42 || caps.GL_ARB_texture_storage) {
            GL42.glTexStorage3D(GL12.GL_TEXTURE_3D, 1, internal, width, height, depth);
        } else {
            GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, internal, width, height, depth, 0,
                    ChaosGlTextureFormats.pixelFormat(format), ChaosGlTextureFormats.pixelType(format),
                            (ByteBuffer) null);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        }
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, previous);
        labelObject(GL11.GL_TEXTURE, id, label);
        ChaosGlDebug.check("ChaosGlExecutor.createTexture3D." + label);
        ChaosGlTexture texture = new ChaosGlTexture(this, label, id, width, height, true);
        texture.depth = depth;
        texture.target = GL12.GL_TEXTURE_3D;
        texture.format = format;
        return texture;
    }

    @Override
    public void writeTexture2D(ChaosGpuTexture texture, int x, int y, int width, int height,
            ChaosGpuTextureFormat format, ByteBuffer data) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
        touch(glTexture);
        unpackTight(format);
        int pixelFormat = ChaosGlTextureFormats.pixelFormat(format);
        int pixelType = ChaosGlTextureFormats.pixelType(format);
        if (hasDirectStateAccess()) {
            GL45C.glTextureSubImage2D(glTexture.id, 0, x, y, width, height, pixelFormat, pixelType, data);
        } else {
            int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, glTexture.id);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, width, height, pixelFormat, pixelType, data);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        }
        ChaosGlDebug.check("ChaosGlExecutor.writeTexture2D." + glTexture.label);
    }

    @Override
    public void writeTexture1D(ChaosGpuTexture texture, int x, int width, ChaosGpuTextureFormat format,
            ByteBuffer data) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
        touch(glTexture);
        unpackTight(format);
        int pixelFormat = ChaosGlTextureFormats.pixelFormat(format);
        int pixelType = ChaosGlTextureFormats.pixelType(format);
        if (hasDirectStateAccess()) {
            GL45C.glTextureSubImage1D(glTexture.id, 0, x, width, pixelFormat, pixelType, data);
        } else {
            int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_1D);
            GL11.glBindTexture(GL11.GL_TEXTURE_1D, glTexture.id);
            GL11.glTexSubImage1D(GL11.GL_TEXTURE_1D, 0, x, width, pixelFormat, pixelType, data);
            GL11.glBindTexture(GL11.GL_TEXTURE_1D, previous);
        }
        ChaosGlDebug.check("ChaosGlExecutor.writeTexture1D." + glTexture.label);
    }

    @Override
    public void writeTexture3D(ChaosGpuTexture texture, int x, int y, int z, int width, int height, int depth,
            ChaosGpuTextureFormat format, ByteBuffer data) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
        touch(glTexture);
        unpackTight(format);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_IMAGES, 0);
        int pixelFormat = ChaosGlTextureFormats.pixelFormat(format);
        int pixelType = ChaosGlTextureFormats.pixelType(format);
        if (hasDirectStateAccess()) {
            GL45C.glTextureSubImage3D(glTexture.id, 0, x, y, z, width, height, depth, pixelFormat, pixelType, data);
        } else {
            int previous = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, glTexture.id);
            GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, x, y, z, width, height, depth, pixelFormat, pixelType, data);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, previous);
        }
        ChaosGlDebug.check("ChaosGlExecutor.writeTexture3D." + glTexture.label);
    }

    private static void unpackTight(ChaosGpuTextureFormat format) {
        int bytesPerPixel = ChaosGlTextureFormats.bytesPerPixel(format);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, bytesPerPixel % 4 == 0 ? 4 : (bytesPerPixel % 2 == 0 ? 2 : 1));
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
    }

    @Override
    public void setSampler(ChaosGpuTexture texture, ChaosGpuSampler sampler) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
        if (glTexture.owned && sampler.equals(glTexture.appliedSampler)) {
            return;
        }
        int target = glTexture.target;
        boolean isDirect = hasDirectStateAccess();
        int previous = 0;
        if (!isDirect) {
            int binding = target == GL12.GL_TEXTURE_3D ? GL12.GL_TEXTURE_BINDING_3D
                    : target == GL11.GL_TEXTURE_1D ? GL11.GL_TEXTURE_BINDING_1D : GL11.GL_TEXTURE_BINDING_2D;
            previous = GL11.glGetInteger(binding);
            GL11.glBindTexture(target, glTexture.id);
        }
        boolean linear = sampler.minFilter() == ChaosGpuSampler.Filter.LINEAR;
        int minFilter = sampler.mipmap()
                ? (linear ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_NEAREST_MIPMAP_NEAREST)
                : (linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_MIN_FILTER, minFilter);
        textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_MAG_FILTER,
                sampler.magFilter() == ChaosGpuSampler.Filter.LINEAR ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        int wrap = sampler.wrap() == ChaosGpuSampler.Wrap.REPEAT ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
        textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_WRAP_S, wrap);
        if (target != GL11.GL_TEXTURE_1D) {
            textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_WRAP_T, wrap);
        }
        if (target == GL12.GL_TEXTURE_3D) {
            textureParameter(glTexture, isDirect, GL12.GL_TEXTURE_WRAP_R, wrap);
        }
        if (glTexture.format != null && glTexture.format.isDepth()) {
            textureParameter(glTexture, isDirect, GL14.GL_TEXTURE_COMPARE_MODE,
                    sampler.compareLessEqual() ? GL30.GL_COMPARE_REF_TO_TEXTURE : GL11.GL_NONE);
            textureParameter(glTexture, isDirect, GL14.GL_TEXTURE_COMPARE_FUNC, GL11.GL_LEQUAL);
        }
        if (!isDirect) {
            GL11.glBindTexture(target, previous);
        }
        glTexture.appliedSampler = glTexture.owned ? sampler : null;
    }

    private static void textureParameter(ChaosGlTexture texture, boolean isDirect, int name, int value) {
        if (isDirect) {
            GL45C.glTextureParameteri(texture.id, name, value);
        } else {
            GL11.glTexParameteri(texture.target, name, value);
        }
    }

    @Override
    public void generateMipmaps(ChaosGpuTexture texture) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
        touch(glTexture);
        if (hasDirectStateAccess()) {
            GL45C.glGenerateTextureMipmap(glTexture.id);
            return;
        }
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, glTexture.id);
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
    }

    private boolean hasDirectStateAccess() {
        if (this.hasDirectStateAccess == null) {
            GLCapabilities caps = GL.getCapabilities();
            this.hasDirectStateAccess = caps.OpenGL45 || caps.GL_ARB_direct_state_access;
        }
        return this.hasDirectStateAccess;
    }

    @Override
    public ChaosGpuRenderTarget createRenderTarget(String label, ChaosGpuTexture[] colorAttachments,
            ChaosGpuTexture depthAttachment) {
        int id = GL30.glGenFramebuffers();
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, id);
        ChaosGlTexture[] colors = new ChaosGlTexture[colorAttachments.length];
        int width = 0;
        int height = 0;
        for (int index = 0; index < colorAttachments.length; index++) {
            colors[index] = (ChaosGlTexture) gl(colorAttachments[index]);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + index, GL11.GL_TEXTURE_2D,
                    colors[index].id, 0);
            width = colors[index].width;
            height = colors[index].height;
        }
        ChaosGlTexture depth = null;
        if (depthAttachment != null) {
            depth = (ChaosGlTexture) gl(depthAttachment);
            int attachment = depthAttachment(depth);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, depth.id, 0);
            width = depth.width;
            height = depth.height;
        }
        if (colors.length == 0) {
            GL11.glDrawBuffer(GL11.GL_NONE);
            GL11.glReadBuffer(GL11.GL_NONE);
        } else {
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        }
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            GL30.glDeleteFramebuffers(id);
            throw new IllegalStateException("Framebuffer '" + label + "' incomplete: 0x" + Integer.toHexString(status));
        }
        labelObject(GL30.GL_FRAMEBUFFER, id, label);
        ChaosGlDebug.check("ChaosGlExecutor.createRenderTarget." + label);
        ChaosGlRenderTarget target = new ChaosGlRenderTarget(this, label, id, colors, depth, width, height, true);
        for (ChaosGlTexture color : colors) {
            color.renderTargets.add(target);
        }
        if (depth != null) {
            depth.renderTargets.add(target);
        }
        return target;
    }

    private static int depthAttachment(ChaosGlTexture depth) {
        return depth.format == ChaosGpuTextureFormat.DEPTH24_STENCIL8 ? GL30.GL_DEPTH_STENCIL_ATTACHMENT
                : GL30.GL_DEPTH_ATTACHMENT;
    }

    @Override
    public ChaosGpuRenderTarget mainRenderTarget() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        ChaosGlTexture color = foreignTexture(main.getColorTextureId(), "main.color");
        color.width = main.width;
        color.height = main.height;
        color.format = ChaosGpuTextureFormat.RGBA8;
        ChaosGlTexture depth = null;
        if (main.useDepth) {
            depth = foreignTexture(main.getDepthTextureId(), "main.depth");
            depth.width = main.width;
            depth.height = main.height;
            depth.format = ChaosGpuTextureFormat.DEPTH24_STENCIL8;
        }
        return new ChaosGlRenderTarget(this, "main", main.frameBufferId, new ChaosGlTexture[]{color}, depth, main.width,
                main.height, false);
    }

    @Override
    public void clearRenderTarget(ChaosGpuRenderTarget target, int attachment, float r, float g, float b, float a) {
        touch((ChaosGlRenderTarget) gl(target));
        this.clearValues[0] = r;
        this.clearValues[1] = g;
        this.clearValues[2] = b;
        this.clearValues[3] = a;
        if (hasDirectStateAccess()) {
            GL45C.glClearNamedFramebufferfv(id(target), GL11.GL_COLOR, attachment, this.clearValues);
            return;
        }
        int previous = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, id(target));
        GL30.glClearBufferfv(GL11.GL_COLOR, attachment, this.clearValues);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previous);
    }

    @Override
    public void clearDepth(ChaosGpuRenderTarget target, float depth) {
        touch((ChaosGlRenderTarget) gl(target));
        boolean isDirect = hasDirectStateAccess();
        int previous = isDirect ? 0 : GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (!isDirect) {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, id(target));
        }
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        if (!depthMask) {
            GL11.glDepthMask(true);
        }
        this.clearDepthValue[0] = depth;
        if (isDirect) {
            GL45C.glClearNamedFramebufferfv(id(target), GL11.GL_DEPTH, 0, this.clearDepthValue);
        } else {
            GL30.glClearBufferfv(GL11.GL_DEPTH, 0, this.clearDepthValue);
        }
        if (!depthMask) {
            GL11.glDepthMask(false);
        }
        if (!isDirect) {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previous);
        }
    }

    @Override
    public void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target) {
        ChaosGlTexture from = (ChaosGlTexture) gl(source);
        ChaosGlTexture to = (ChaosGlTexture) gl(target);
        touch(from);
        touch(to);
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL43 || caps.GL_ARB_copy_image) {
            GL43.glCopyImageSubData(from.id, from.target, 0, 0, 0, 0, to.id, to.target, 0, 0, 0, 0,
                    Math.min(from.width, to.width), Math.min(from.height, to.height), 1);
            return;
        }
        blit(from, to, from.format != null && from.format.isDepth() ? GL11.GL_DEPTH_BUFFER_BIT
                : GL11.GL_COLOR_BUFFER_BIT, false);
    }

    @Override
    public void copyDepth(ChaosGpuRenderTarget source, ChaosGpuRenderTarget target) {
        ChaosGlRenderTarget from = (ChaosGlRenderTarget) gl(source);
        ChaosGlRenderTarget to = (ChaosGlRenderTarget) gl(target);
        touch(from);
        touch(to);
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.id);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.id);
        GL30.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_DEPTH_BUFFER_BIT,
                GL11.GL_NEAREST);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    @Override
    public void blitColor(ChaosGpuRenderTarget source, int sourceAttachment, ChaosGpuRenderTarget target,
            int targetAttachment, boolean linear) {
        ChaosGlRenderTarget from = (ChaosGlRenderTarget) gl(source);
        ChaosGlRenderTarget to = (ChaosGlRenderTarget) gl(target);
        touch(from);
        touch(to);
        if (hasDirectStateAccess()) {
            GL45C.glNamedFramebufferReadBuffer(from.id, GL30.GL_COLOR_ATTACHMENT0 + sourceAttachment);
            GL45C.glNamedFramebufferDrawBuffer(to.id, GL30.GL_COLOR_ATTACHMENT0 + targetAttachment);
            GL45C.glBlitNamedFramebuffer(from.id, to.id, 0, 0, from.width, from.height, 0, 0, to.width, to.height,
                    GL11.GL_COLOR_BUFFER_BIT, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
            GL45C.glNamedFramebufferDrawBuffer(to.id, GL30.GL_COLOR_ATTACHMENT0);
            to.forgetDrawBuffers();
            return;
        }
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.id);
        GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0 + sourceAttachment);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.id);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0 + targetAttachment);
        GL30.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT,
                linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        to.forgetDrawBuffers();
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    private void blit(ChaosGlTexture from, ChaosGlTexture to, int mask, boolean linear) {
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (this.blitRead == 0) {
            this.blitRead = GL30.glGenFramebuffers();
            this.blitDraw = GL30.glGenFramebuffers();
        }
        int attachment = mask == GL11.GL_DEPTH_BUFFER_BIT ? GL30.GL_DEPTH_ATTACHMENT : GL30.GL_COLOR_ATTACHMENT0;
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.blitRead);
        GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, from.id, 0);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.blitDraw);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, to.id, 0);
        GL30.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, mask,
                linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, 0, 0);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, 0, 0);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    @Override
    public ChaosGpuTexture minecraftTexture(ResourceLocation location) {
        int id = Minecraft.getInstance().getTextureManager().getTexture(location).getId();
        ChaosGlTexture cached = this.foreignTextures.get(id);
        if (cached != null && !cached.isClosed()) {
            return cached;
        }
        return foreignTexture(id, location.toString());
    }

    @Override
    public ChaosGpuTexture lightmapTexture() {
        return this.hostGlobals.shaderTexture(ChaosGpuLayout.UNIT_LIGHTMAP);
    }

    @Override
    public ChaosGpuHostGlobals hostGlobals() {
        return this.hostGlobals;
    }

    ChaosGlTexture foreignTexture(int id, String label) {
        ChaosGlTexture texture = this.foreignTextures.get(id);
        if (texture == null || texture.isClosed()) {
            texture = new ChaosGlTexture(this, label, id, 0, 0, false);
            this.foreignTextures.put(id, texture);
        }
        return texture;
    }

    @Override
    public ChaosGpuDepthTarget currentDepthTarget() {
        int type = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER,
                GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);
        if (type != GL11.GL_TEXTURE) {
            return null;
        }
        int id = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER,
                GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
        if (id == 0) {
            return null;
        }
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        boolean compare = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE) != GL11.GL_NONE;
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        ChaosGlTexture texture = foreignTexture(id, "depth");
        texture.width = width;
        texture.height = height;
        return new ChaosGpuDepthTarget(texture, width, height, compare);
    }

    @Override
    public ChaosGpuVertexInput createVertexInput(ChaosGpuVertexInputDescriptor descriptor) {
        ChaosGlVertexInput input = new ChaosGlVertexInput(this, descriptor, GL30.glGenVertexArrays());
        for (ChaosGpuVertexAttribute attribute : descriptor.attributes()) {
            ChaosGlBuffer buffer = gl(attribute.buffer());
            if (!buffer.dependents.contains(input)) {
                buffer.dependents.add(input);
            }
        }
        if (descriptor.indexBuffer() != null) {
            ChaosGlBuffer indices = gl(descriptor.indexBuffer());
            if (!indices.dependents.contains(input)) {
                indices.dependents.add(input);
            }
        }
        specifyVertexInput(input);
        return input;
    }

    private static void specifyVertexInput(ChaosGlVertexInput input) {
        ChaosGpuVertexInputDescriptor descriptor = input.descriptor;
        int previous = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        GL30.glBindVertexArray(input.id);
        for (ChaosGpuVertexAttribute attribute : descriptor.attributes()) {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, gl(attribute.buffer()).id);
            GL20.glEnableVertexAttribArray(attribute.location());
            if (attribute.kind() == ChaosGpuVertexAttribute.Kind.INTEGER) {
                GL30.glVertexAttribIPointer(attribute.location(), attribute.components(), glType(attribute.type()),
                        attribute.stride(), attribute.offset());
            } else {
                GL20.glVertexAttribPointer(attribute.location(), attribute.components(), glType(attribute.type()),
                        attribute.kind() == ChaosGpuVertexAttribute.Kind.NORMALIZED, attribute.stride(),
                                attribute.offset());
            }
            if (attribute.divisor() != 0) {
                GLCapabilities caps = GL.getCapabilities();
                if (caps.OpenGL33) {
                    GL33.glVertexAttribDivisor(attribute.location(), attribute.divisor());
                } else if (caps.GL_ARB_instanced_arrays) {
                    ARBInstancedArrays.glVertexAttribDivisorARB(attribute.location(), attribute.divisor());
                } else {
                    throw new IllegalStateException("Instanced vertex arrays are not supported by the current OpenGL " +
                            "context");
                }
            }
        }
        if (descriptor.indexBuffer() != null) {
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, gl(descriptor.indexBuffer()).id);
        }
        GL30.glBindVertexArray(previous);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        BufferUploader.invalidate();
        ChaosGlDebug.check("ChaosGlExecutor.specifyVertexInput." + descriptor.label());
    }

    @Override
    public ChaosGpuPipeline createPipeline(ChaosGpuPipelineDescriptor descriptor) {
        return beginPipeline(descriptor).finish();
    }

    @Override
    public ChaosGpuPendingPipeline beginPipeline(ChaosGpuPipelineDescriptor descriptor) {
        return ChaosGlPendingPipeline.begin(this, this.programCache, descriptor);
    }

    @Override
    public ChaosGpuRenderPass beginRenderPass(String label) {
        return this.renderPass.begin(label);
    }

    @Override
    public ChaosGpuComputePass beginComputePass(String label) {
        return this.computePass.begin(label);
    }

    @Override
    public void bindHost(ChaosGpuBindings bindings) {
        ChaosGpuCommandCounter counter = this.commandCounter;
        if (counter != null) {
            counter.countResourceBinds(bindings.size());
        }
        ChaosGlPass.applyBindings(this, bindings);
    }

    void bindUniformBuffer(int slot, int buffer) {
        if (slot < UNIFORM_BUFFER_SLOTS) {
            if (buffer != 0 && this.boundUniformBuffers[slot] == buffer) {
                return;
            }
            this.boundUniformBuffers[slot] = buffer;
        }
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, slot, buffer);
    }

    boolean isRawTextureBound(int unit, int kind, int texture) {
        return texture != 0 && unit < RAW_TEXTURE_UNITS
                && this.boundRawTextures[unit * RAW_TEXTURE_KINDS + kind] == texture;
    }

    void rememberRawTexture(int unit, int kind, int texture) {
        if (unit < RAW_TEXTURE_UNITS) {
            this.boundRawTextures[unit * RAW_TEXTURE_KINDS + kind] = texture;
        }
    }

    private void forgetCachedBindings() {
        Arrays.fill(this.boundUniformBuffers, 0);
        Arrays.fill(this.boundRawTextures, 0);
    }

    @Override
    public ChaosGpuTimer createTimer(String label, int scopes, int markersPerFrame) {
        if (!supports(ChaosGpuFeature.TIMER_QUERY)) {
            throw new UnsupportedOperationException("GPU timer '" + label + "' needs timestamp queries");
        }
        return new ChaosGlTimer(this, label, scopes, markersPerFrame);
    }

    @Override
    public void countCommands(ChaosGpuCommandCounter counter) {
        this.commandCounter = counter;
    }

    @Override
    public void barrier(int barriers) {
        if (barriers != 0) {
            GL42.glMemoryBarrier(glBarriers(barriers));
        }
    }

    @Override
    public void finish() {
        GL11.glFinish();
    }

    @Override
    public void captureHostState(ChaosGpuHostState state, int parts) {
        state.parts(parts);
        if ((parts & ChaosGpuHostState.PIPELINE) != 0) {
            state.value(0, GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM));
        }
        if ((parts & ChaosGpuHostState.VERTEX_INPUT) != 0) {
            state.value(1, ChaosGlDebug.captureVertexArrayBinding("ChaosGlExecutor.captureHostState"));
        }
        if ((parts & ChaosGpuHostState.TEXTURE_UNIT) != 0) {
            state.value(2, activeUnit());
        }
        if ((parts & ChaosGpuHostState.FRAMEBUFFER) != 0) {
            state.value(3, GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING));
        }
    }

    @Override
    public void restoreHostState(ChaosGpuHostState state) {
        int parts = state.parts();
        if ((parts & ChaosGpuHostState.PIPELINE) != 0) {
            GL20.glUseProgram(state.value(0));
            ChaosGlInterop.forgetBoundPipeline();
        }
        if ((parts & ChaosGpuHostState.VERTEX_INPUT) != 0) {
            this.renderPass.forgetFullscreenVertexArray();
            ChaosGlDebug.restoreVertexArrayBinding(state.value(1), "ChaosGlExecutor.restoreHostState");
        }
        if ((parts & ChaosGpuHostState.TEXTURE_UNIT) != 0) {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + state.value(2));
        }
        if ((parts & ChaosGpuHostState.FRAMEBUFFER) != 0) {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, state.value(3));
        }
    }

    @Override
    public void releaseVertexInput() {
        this.renderPass.releaseFullscreenVertexArray();
    }

    @Override
    public void forgetHostBindings() {
        forgetCachedBindings();
    }

    @Override
    public void endFrame() {
        this.deletions.endFrame();
        forgetCachedBindings();
    }

    @Override
    public void flushCompute() {
    }

    @Override
    public void flushDeletions() {
        this.deletions.flush();
        forgetCachedBindings();
        this.foreignTextures.clear();
    }

    @Override
    public void checkErrors(String stage) {
        ChaosGlDebug.check(stage);
    }

    @Override
    public boolean failIfErrored(String stage) {
        return ChaosGlDebug.failIfErrored(stage);
    }

    static int activeUnit() {
        return GlStateManager._getActiveTexture() - GL13.GL_TEXTURE0;
    }

    static ChaosGlResource gl(Object resource) {
        if (resource instanceof ChaosGlResource glResource) {
            if (glResource.isClosed()) {
                throw new IllegalStateException("ChaosGpu resource used after close: " + glResource);
            }
            return glResource;
        }
        throw new IllegalArgumentException("Not an OpenGL resource: " + resource);
    }

    static ChaosGlBuffer gl(ChaosGpuBuffer buffer) {
        return (ChaosGlBuffer) gl((Object) buffer);
    }

    static int id(Object resource) {
        return resource == null ? 0 : gl(resource).id;
    }

    static int glUsage(ChaosGpuBufferUsage usage) {
        return switch (usage) {
            case STATIC -> GL15.GL_STATIC_DRAW;
            case DYNAMIC -> GL15.GL_DYNAMIC_DRAW;
            case STREAM -> GL15.GL_STREAM_DRAW;
        };
    }

    static int glFormat(ChaosGpuTextureBufferFormat format) {
        return switch (format) {
            case R8I -> GL30.GL_R8I;
            case R32I -> GL30.GL_R32I;
            case R32F -> GL30.GL_R32F;
            case RGBA8 -> GL11.GL_RGBA8;
            case RGBA32I -> GL30.GL_RGBA32I;
            case RGBA32F -> GL30.GL_RGBA32F;
        };
    }

    static int glType(ChaosGpuAttributeType type) {
        return switch (type) {
            case FLOAT -> GL11.GL_FLOAT;
            case BYTE -> GL11.GL_BYTE;
            case SHORT -> GL11.GL_SHORT;
            case UNSIGNED_BYTE -> GL11.GL_UNSIGNED_BYTE;
            case SIGNED_INT -> GL11.GL_INT;
            case UNSIGNED_INT -> GL11.GL_UNSIGNED_INT;
        };
    }

    static int glPrimitive(ChaosGpuPrimitive primitive) {
        return switch (primitive) {
            case POINTS -> GL11.GL_POINTS;
            case TRIANGLES -> GL11.GL_TRIANGLES;
        };
    }

    static int glTextureFormat(ChaosGpuTextureFormat format) {
        return ChaosGlTextureFormats.internal(format);
    }

    static int glBarriers(int barriers) {
        int bits = 0;
        if ((barriers & ChaosGpuBarrier.SHADER_STORAGE) != 0) {
            bits |= GL43.GL_SHADER_STORAGE_BARRIER_BIT;
        }
        if ((barriers & ChaosGpuBarrier.COMMAND) != 0) {
            bits |= GL42.GL_COMMAND_BARRIER_BIT;
        }
        if ((barriers & ChaosGpuBarrier.VERTEX_ATTRIB) != 0) {
            bits |= GL42.GL_VERTEX_ATTRIB_ARRAY_BARRIER_BIT;
        }
        if ((barriers & ChaosGpuBarrier.TEXTURE_FETCH) != 0) {
            bits |= GL42.GL_TEXTURE_FETCH_BARRIER_BIT;
        }
        if ((barriers & ChaosGpuBarrier.TEXTURE_UPDATE) != 0) {
            bits |= GL42.GL_TEXTURE_UPDATE_BARRIER_BIT;
        }
        if ((barriers & ChaosGpuBarrier.BUFFER_UPDATE) != 0) {
            bits |= GL42.GL_BUFFER_UPDATE_BARRIER_BIT;
        }
        if ((barriers & ChaosGpuBarrier.SHADER_IMAGE_ACCESS) != 0) {
            bits |= GL42.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT;
        }
        if ((barriers & ChaosGpuBarrier.TRANSFORM_FEEDBACK) != 0) {
            bits |= GL42.GL_TRANSFORM_FEEDBACK_BARRIER_BIT;
        }
        return bits;
    }

    static void drawInstanced(int mode, int first, int count, int instances) {
        if (GL.getCapabilities().OpenGL31) {
            GL31.glDrawArraysInstanced(mode, first, count, instances);
        } else {
            ARBDrawInstanced.glDrawArraysInstancedARB(mode, first, count, instances);
        }
    }

    private static String glString(int name) {
        String value = GL11.glGetString(name);
        return value == null ? "" : value;
    }
}

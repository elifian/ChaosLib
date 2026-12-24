//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAccess;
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
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPassDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerObject;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureViewDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTimer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTransitions;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexAttribute;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosCoreConfig;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.ARBDrawInstanced;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.ARBTextureBufferObject;
import org.lwjgl.opengl.ATIMeminfo;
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
import org.lwjgl.opengl.NVTextureBarrier;
import org.lwjgl.opengl.NVXGPUMemoryInfo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

@ClientOnly
public final class ChaosGlExecutor implements ChaosGpuExecutor {
    static final int CACHED_TEXTURE_UNITS = 12;
    private static final int UNKNOWN_COUNTER_BITS = -1;
    private static final long UNKNOWN_MEMORY = -1L;
    private static final long BYTES_PER_KILOBYTE = 1024L;
    private static final int ATI_MEMINFO_VALUES = 4;
    private static final int UNIFORM_BUFFER_SLOTS = 16;
    private static final int RAW_TEXTURE_UNITS = 32;
    static final int RAW_TEXTURE_BUFFER = 0;
    static final int RAW_TEXTURE_1D = 1;
    static final int RAW_TEXTURE_2D = 2;
    static final int RAW_TEXTURE_3D = 3;
    static final int RAW_TEXTURE_2D_ARRAY = 4;
    static final int RAW_TEXTURE_CUBE = 5;
    private static final int RAW_TEXTURE_KINDS = 6;
    private static final int TRACKED_SAMPLER_UNITS = Long.SIZE;
    private static final int CUBE_FACES = 6;
    private static final int DEPTH_TEST_VALUE = 4;
    private static final int DEPTH_MASK_VALUE = 5;
    private static final int DEPTH_FUNC_VALUE = 6;
    private static final int CULL_VALUE = 7;
    private static final int CULL_FACE_VALUE = 8;
    private static final int BLEND_VALUE = 9;
    private static final int BLEND_SRC_RGB_VALUE = 10;
    private static final int BLEND_DST_RGB_VALUE = 11;
    private static final int BLEND_SRC_ALPHA_VALUE = 12;
    private static final int BLEND_DST_ALPHA_VALUE = 13;
    private static final int SCISSOR_VALUE = 14;
    private static final int VIEWPORT_VALUE = 15;
    private static final int CLIP_ORIGIN_VALUE = 19;
    private static final int CLIP_DEPTH_VALUE = 20;

    final ChaosGlDeletionQueue deletions = new ChaosGlDeletionQueue();
    private final Int2ObjectOpenHashMap<ChaosGlTexture> foreignTextures = new Int2ObjectOpenHashMap<>();
    private final ChaosGlRenderPass renderPass = new ChaosGlRenderPass(this);
    final ChaosGlFramebuffers framebuffers = new ChaosGlFramebuffers(this);
    private final ChaosGlComputePass computePass = new ChaosGlComputePass(this);
    private final ChaosGlHostGlobals hostGlobals = new ChaosGlHostGlobals(this);
    private final Map<ChaosGpuTextureFormat, Boolean> colorRenderableFormats = new EnumMap<>(ChaosGpuTextureFormat.class);
    final ChaosGlProgramCache programCache;
    private final ChaosGlCompilePool compilePool;
    /** Vertex source of priming draws, which read no vertex. */
    private int primeBuffer;
    ChaosGpuCommandCounter commandCounter;
    private final int[] boundRawTextures = new int[RAW_TEXTURE_UNITS * RAW_TEXTURE_KINDS];
    private final int[] boundUniformBuffers = new int[UNIFORM_BUFFER_SLOTS];
    private long boundSamplerUnits;
    private boolean hasCachedBindings;
    private final float[] clearValues = new float[4];
    private final float[] clearDepthValue = new float[1];
    private int[][] sequentialAttachments = new int[0][];
    private int timestampCounterBits = UNKNOWN_COUNTER_BITS;
    private int blitRead;
    private int blitDraw;
    private int maxTextureSize;
    private int maxDrawBuffers;
    private Boolean hasDirectStateAccess;
    private Boolean hasObjectLabels;

    public ChaosGlExecutor() {
        this(() -> Minecraft.getInstance().gameDirectory.toPath().resolve("cache/chaoslib/gl"), () -> ChaosCoreConfig.get().shaderCompileHelpers);
    }

    /**
     * Executor whose program binaries and compile helper files live under {@code programCacheDirectory}; tests point it
     * away from the game.
     *
     * @param usesCompileHelpers read at each program cache miss of {@link #beginPipeline}
     */
    ChaosGlExecutor(Supplier<Path> programCacheDirectory, BooleanSupplier usesCompileHelpers) {
        this.programCache = new ChaosGlProgramCache(programCacheDirectory, this.deletions);
        this.compilePool = new ChaosGlCompilePool(programCacheDirectory, usesCompileHelpers);
    }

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
            case MULTI_DRAW_INDIRECT -> caps.OpenGL43 || (caps.GL_ARB_compute_shader && caps.GL_ARB_shader_storage_buffer_object && caps.GL_ARB_multi_draw_indirect);
            case BUFFER_CLEAR -> caps.OpenGL43 || caps.GL_ARB_clear_buffer_object;
            case TIMER_QUERY -> (caps.OpenGL33 || caps.GL_ARB_timer_query) && timestampCounterBits() > 0;
            case TEXTURE_2D_ARRAY, TEXTURE_CUBE -> caps.OpenGL30;
            case TEXTURE_VIEW -> caps.OpenGL43 || caps.GL_ARB_texture_view;
            case SAMPLER_OBJECT -> caps.OpenGL33 || caps.GL_ARB_sampler_objects;
            case SPIRV_SHADER, SPECIALIZATION_CONSTANT -> false;
            case EXPLICIT_BINDING -> caps.OpenGL42 || caps.GL_ARB_shading_language_420pack;
            case PROGRAM_CACHE -> this.programCache.isAvailable();
            case ATTACHMENT_INVALIDATE -> caps.OpenGL43 || caps.GL_ARB_invalidate_subdata;
        };
    }

    private int timestampCounterBits() {
        if (this.timestampCounterBits == UNKNOWN_COUNTER_BITS) {
            this.timestampCounterBits = GL15.glGetQueryi(GL33.GL_TIMESTAMP, GL15.GL_QUERY_COUNTER_BITS);
        }
        return this.timestampCounterBits;
    }

    void labelObject(int identifier, int id, String label) {
        if (this.hasObjectLabels == null) {
            GLCapabilities caps = GL.getCapabilities();
            this.hasObjectLabels = caps.OpenGL43 || caps.GL_KHR_debug;
        }
        if (this.hasObjectLabels) GL43.glObjectLabel(identifier, id, label);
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
    public long videoMemoryTotalBytes() {
        if (!GL.getCapabilities().GL_NVX_gpu_memory_info) return UNKNOWN_MEMORY;
        return GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_DEDICATED_VIDMEM_NVX) * BYTES_PER_KILOBYTE;
    }

    @Override
    public long videoMemoryFreeBytes() {
        GLCapabilities capabilities = GL.getCapabilities();
        if (capabilities.GL_NVX_gpu_memory_info) {
            return GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_CURRENT_AVAILABLE_VIDMEM_NVX) * BYTES_PER_KILOBYTE;
        }
        if (!capabilities.GL_ATI_meminfo) return UNKNOWN_MEMORY;
        int[] textureMemory = new int[ATI_MEMINFO_VALUES];
        GL11.glGetIntegerv(ATIMeminfo.GL_TEXTURE_FREE_MEMORY_ATI, textureMemory);
        return textureMemory[0] * BYTES_PER_KILOBYTE;
    }

    @Override
    public int maxVertexTextureUnits() {
        return Math.min(GL11.glGetInteger(GL20.GL_MAX_TEXTURE_IMAGE_UNITS), GL11.glGetInteger(GL20.GL_MAX_VERTEX_TEXTURE_IMAGE_UNITS));
    }

    @Override
    public int maxTextureSize() {
        if (this.maxTextureSize == 0) this.maxTextureSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        return this.maxTextureSize;
    }

    int maxDrawBuffers() {
        if (this.maxDrawBuffers == 0) {
            this.maxDrawBuffers = Math.min(GL11.glGetInteger(GL20.GL_MAX_DRAW_BUFFERS), ChaosGpuRenderState.MAX_ATTACHMENTS);
        }
        return this.maxDrawBuffers;
    }

    @Override
    public boolean isColorRenderable(ChaosGpuTextureFormat format) {
        if (format.isDepth()) return false;
        return this.colorRenderableFormats.computeIfAbsent(format, ChaosGlExecutor::probeColorRenderable);
    }

    private static boolean probeColorRenderable(ChaosGpuTextureFormat format) {
        ChaosGlDebug.drain("ChaosGlExecutor.isColorRenderable.before");
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int previousFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, ChaosGlTextureFormats.internal(format), 1, 1, 0, ChaosGlTextureFormats.pixelFormat(format), ChaosGlTextureFormats.pixelType(format), (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        int framebuffer = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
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
        while (GL11.glGetError() != GL11.GL_NO_ERROR) hadErrors = true;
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
        ChaosGlDebug.drain("ChaosGlExecutor.resizeBuffer.before." + target.label);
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

    int use(ChaosGpuBuffer buffer) {
        return gl(buffer).id;
    }

    private void moveStorage(ChaosGlBuffer target, int replacement, long bytes, long preservedBytes) {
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
            if (dependent instanceof ChaosGlTexture view) attachTextureBuffer(view, target, view.bufferFormat);
            else if (dependent instanceof ChaosGlVertexInput input) specifyVertexInput(input);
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
    public void copyBuffer(ChaosGpuBuffer source, ChaosGpuBuffer target, long sourceOffset, long targetOffset, long bytes) {
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, use(source));
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, use(target));
        GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER, sourceOffset, targetOffset, bytes);
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    @Override
    public void clearBuffer(ChaosGpuBuffer buffer) {
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, use(buffer));
        if (supports(ChaosGpuFeature.BUFFER_CLEAR)) GL43.glClearBufferData(GL31.GL_COPY_WRITE_BUFFER, GL30.GL_R32UI, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_INT, (IntBuffer) null);
        else uploadZeros(buffer.size());
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    private static long zeroScratch;
    private static long zeroScratchBytes;

    private static void uploadZeros(long bytes) {
        if (zeroScratchBytes < bytes) {
            if (zeroScratch != 0L) MemoryUtil.nmemFree(zeroScratch);
            zeroScratch = MemoryUtil.nmemCalloc(1L, bytes);
            zeroScratchBytes = bytes;
        }
        GL15.nglBufferSubData(GL31.GL_COPY_WRITE_BUFFER, 0L, bytes, zeroScratch);
    }

    @Override
    public ChaosGpuTexture createTextureBuffer(String label, ChaosGpuBuffer buffer, ChaosGpuTextureBufferFormat format) {
        ChaosGlTexture texture = new ChaosGlTexture(this, label, GL11.glGenTextures(), 0, 0, true);
        retargetTextureBuffer(texture, buffer, format);
        return texture;
    }

    @Override
    public void retargetTextureBuffer(ChaosGpuTexture texture, ChaosGpuBuffer buffer, ChaosGpuTextureBufferFormat format) {
        ChaosGlTexture view = (ChaosGlTexture) gl(texture);
        if (view.source != null) view.source.dependents.remove(view);
        ChaosGlBuffer source = buffer == null ? null : gl(buffer);
        view.source = source;
        view.bufferFormat = format;
        if (source != null) source.dependents.add(view);
        attachTextureBuffer(view, source, format);
    }

    private static void attachTextureBuffer(ChaosGlTexture view, ChaosGlBuffer source, ChaosGpuTextureBufferFormat format) {
        int previousUnit = activeUnit();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, view.id);
        int bufferId = source == null ? 0 : source.id;
        if (GL.getCapabilities().OpenGL31) {
            GL31.glTexBuffer(GL31.GL_TEXTURE_BUFFER, glFormat(format), bufferId);
        } else {
            ARBTextureBufferObject.glTexBufferARB(ARBTextureBufferObject.GL_TEXTURE_BUFFER_ARB, glFormat(format), bufferId);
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
            GL11.glTexImage1D(GL11.GL_TEXTURE_1D, 0, internal, width, 0, ChaosGlTextureFormats.pixelFormat(format), ChaosGlTextureFormats.pixelType(format), (ByteBuffer) null);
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
    public ChaosGpuTexture createTexture2D(String label, ChaosGpuTextureFormat format, int width, int height, int levels) {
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
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, internal, Math.max(1, width >> level), Math.max(1, height >> level), 0, pixelFormat, pixelType, (ByteBuffer) null);
            }
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels - 1);
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, levels > 1 ? GL11.GL_NEAREST_MIPMAP_NEAREST : GL11.GL_NEAREST);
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
    public ChaosGpuTexture createTexture3D(String label, ChaosGpuTextureFormat format, int width, int height, int depth) {
        int id = GL11.glGenTextures();
        int previous = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
        int internal = ChaosGlTextureFormats.internal(format);
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL42 || caps.GL_ARB_texture_storage) {
            GL42.glTexStorage3D(GL12.GL_TEXTURE_3D, 1, internal, width, height, depth);
        } else {
            GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, internal, width, height, depth, 0, ChaosGlTextureFormats.pixelFormat(format), ChaosGlTextureFormats.pixelType(format), (ByteBuffer) null);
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
    public ChaosGpuTexture createTexture(ChaosGpuTextureDescriptor descriptor) {
        ChaosGpuTextureType type = descriptor.type();
        int target = glTarget(type);
        int id = GL11.glGenTextures();
        int previous = GL11.glGetInteger(textureBinding(target));
        GL11.glBindTexture(target, id);
        int internal = ChaosGlTextureFormats.internal(descriptor.format());
        int width = descriptor.width();
        int height = descriptor.height();
        int depthOrLayers = descriptor.depthOrLayers();
        int levels = descriptor.levels();
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL42 || caps.GL_ARB_texture_storage) {
            switch (type) {
                case TEXTURE_1D -> GL42.glTexStorage1D(target, levels, internal, width);
                case TEXTURE_2D, TEXTURE_CUBE -> GL42.glTexStorage2D(target, levels, internal, width, height);
                case TEXTURE_2D_ARRAY, TEXTURE_3D -> GL42.glTexStorage3D(target, levels, internal, width, height, depthOrLayers);
            }
        } else {
            allocateLevels(descriptor, target, internal);
            GL11.glTexParameteri(target, GL12.GL_TEXTURE_MAX_LEVEL, levels - 1);
        }
        GL11.glTexParameteri(target, GL11.GL_TEXTURE_MIN_FILTER, levels > 1 ? GL11.GL_NEAREST_MIPMAP_NEAREST : GL11.GL_NEAREST);
        GL11.glTexParameteri(target, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(target, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(target, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(target, GL12.GL_TEXTURE_WRAP_R, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(target, previous);
        labelObject(GL11.GL_TEXTURE, id, descriptor.label());
        ChaosGlDebug.check("ChaosGlExecutor.createTexture." + descriptor.label());
        ChaosGlTexture texture = new ChaosGlTexture(this, descriptor.label(), id, width, height, true);
        texture.target = target;
        texture.format = descriptor.format();
        texture.levels = levels;
        texture.depth = descriptor.depth();
        texture.layers = descriptor.layers();
        return texture;
    }

    private static void allocateLevels(ChaosGpuTextureDescriptor descriptor, int target, int internal) {
        int pixelFormat = ChaosGlTextureFormats.pixelFormat(descriptor.format());
        int pixelType = ChaosGlTextureFormats.pixelType(descriptor.format());
        for (int level = 0; level < descriptor.levels(); level++) {
            int width = ChaosGpuTextureDescriptor.levelSize(descriptor.width(), level);
            int height = ChaosGpuTextureDescriptor.levelSize(descriptor.height(), level);
            switch (descriptor.type()) {
                case TEXTURE_1D -> GL11.glTexImage1D(target, level, internal, width, 0, pixelFormat, pixelType, (ByteBuffer) null);
                case TEXTURE_2D -> GL11.glTexImage2D(target, level, internal, width, height, 0, pixelFormat, pixelType, (ByteBuffer) null);
                case TEXTURE_CUBE -> {
                    for (int face = 0; face < CUBE_FACES; face++) {
                        GL11.glTexImage2D(GL13.GL_TEXTURE_CUBE_MAP_POSITIVE_X + face, level, internal, width, height, 0, pixelFormat, pixelType, (ByteBuffer) null);
                    }
                }
                case TEXTURE_2D_ARRAY -> GL12.glTexImage3D(target, level, internal, width, height, descriptor.layers(), 0, pixelFormat, pixelType, (ByteBuffer) null);
                case TEXTURE_3D -> GL12.glTexImage3D(target, level, internal, width, height, ChaosGpuTextureDescriptor.levelSize(descriptor.depth(), level), 0, pixelFormat, pixelType, (ByteBuffer) null);
            }
        }
    }

    @Override
    public ChaosGpuTexture createTextureView(ChaosGpuTexture texture, ChaosGpuTextureViewDescriptor descriptor) {
        ChaosGlTexture parent = (ChaosGlTexture) gl(texture);
        int width = ChaosGpuTextureDescriptor.levelSize(parent.width, descriptor.baseLevel());
        int height = ChaosGpuTextureDescriptor.levelSize(parent.height, descriptor.baseLevel());
        String label = parent.label + ".view";
        ChaosGlTexture view;
        if (supports(ChaosGpuFeature.TEXTURE_VIEW)) {
            int id = GL11.glGenTextures();
            GL43.glTextureView(id, glTarget(descriptor.type()), parent.id, ChaosGlTextureFormats.internal(parent.format), descriptor.baseLevel(), descriptor.levelCount(), descriptor.baseLayer(), descriptor.layerCount());
            labelObject(GL11.GL_TEXTURE, id, label);
            ChaosGlDebug.check("ChaosGlExecutor.createTextureView." + label);
            view = new ChaosGlTexture(this, label, id, width, height, true);
        } else if (descriptor.coversWhole(textureType(parent.target), parent.levels, parent.layers)) {
            view = new ChaosGlTexture(this, label, parent.id, width, height, false);
        } else {
            throw new UnsupportedOperationException("Texture view of '" + parent.label + "' needs GL 4.3 or ARB_texture_view");
        }
        view.target = glTarget(descriptor.type());
        view.format = parent.format;
        view.levels = descriptor.levelCount();
        view.layers = descriptor.layerCount();
        view.depth = descriptor.type() == ChaosGpuTextureType.TEXTURE_3D ? ChaosGpuTextureDescriptor.levelSize(parent.depth, descriptor.baseLevel()) : 1;
        return view;
    }

    static int glTarget(ChaosGpuTextureType type) {
        return switch (type) {
            case TEXTURE_1D -> GL11.GL_TEXTURE_1D;
            case TEXTURE_2D -> GL11.GL_TEXTURE_2D;
            case TEXTURE_2D_ARRAY -> GL30.GL_TEXTURE_2D_ARRAY;
            case TEXTURE_CUBE -> GL13.GL_TEXTURE_CUBE_MAP;
            case TEXTURE_3D -> GL12.GL_TEXTURE_3D;
        };
    }

    private static ChaosGpuTextureType textureType(int target) {
        return switch (target) {
            case GL11.GL_TEXTURE_1D -> ChaosGpuTextureType.TEXTURE_1D;
            case GL30.GL_TEXTURE_2D_ARRAY -> ChaosGpuTextureType.TEXTURE_2D_ARRAY;
            case GL13.GL_TEXTURE_CUBE_MAP -> ChaosGpuTextureType.TEXTURE_CUBE;
            case GL12.GL_TEXTURE_3D -> ChaosGpuTextureType.TEXTURE_3D;
            default -> ChaosGpuTextureType.TEXTURE_2D;
        };
    }

    private static int textureBinding(int target) {
        return switch (target) {
            case GL11.GL_TEXTURE_1D -> GL11.GL_TEXTURE_BINDING_1D;
            case GL30.GL_TEXTURE_2D_ARRAY -> GL30.GL_TEXTURE_BINDING_2D_ARRAY;
            case GL13.GL_TEXTURE_CUBE_MAP -> GL13.GL_TEXTURE_BINDING_CUBE_MAP;
            case GL12.GL_TEXTURE_3D -> GL12.GL_TEXTURE_BINDING_3D;
            default -> GL11.GL_TEXTURE_BINDING_2D;
        };
    }

    @Override
    public ChaosGpuSamplerObject createSampler(ChaosGpuSamplerDescriptor descriptor) {
        return ChaosGlSampler.create(this, descriptor);
    }

    void bindSampler(int unit, int sampler) {
        GL33.glBindSampler(unit, sampler);
        if (unit < TRACKED_SAMPLER_UNITS) {
            if (sampler == 0) this.boundSamplerUnits &= ~(1L << unit);
            else this.boundSamplerUnits |= 1L << unit;
        }
    }

    /** Unbinds sampler objects a pass bound, so host draws after it sample with each texture's own state again. */
    void releaseSamplers() {
        long units = this.boundSamplerUnits;
        while (units != 0L) {
            int unit = Long.numberOfTrailingZeros(units);
            GL33.glBindSampler(unit, 0);
            units &= units - 1L;
        }
        this.boundSamplerUnits = 0L;
    }

    @Override
    public void writeTexture2D(ChaosGpuTexture texture, int x, int y, int width, int height, ChaosGpuTextureFormat format, ByteBuffer data) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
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
    public void writeTexture1D(ChaosGpuTexture texture, int x, int width, ChaosGpuTextureFormat format, ByteBuffer data) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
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
    public void writeTexture3D(ChaosGpuTexture texture, int x, int y, int z, int width, int height, int depth, ChaosGpuTextureFormat format, ByteBuffer data) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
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
        if (glTexture.owned && sampler.equals(glTexture.appliedSampler)) return;
        int target = glTexture.target;
        boolean isDirect = hasDirectStateAccess();
        int previous = 0;
        if (!isDirect) {
            int binding;
            if (target == GL12.GL_TEXTURE_3D) binding = GL12.GL_TEXTURE_BINDING_3D;
            else if (target == GL11.GL_TEXTURE_1D) binding = GL11.GL_TEXTURE_BINDING_1D;
            else binding = GL11.GL_TEXTURE_BINDING_2D;
            previous = GL11.glGetInteger(binding);
            GL11.glBindTexture(target, glTexture.id);
        }
        boolean linear = sampler.minFilter() == ChaosGpuSampler.Filter.LINEAR;
        int minFilter = sampler.mipmap() ? (linear ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_NEAREST_MIPMAP_NEAREST) : (linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_MIN_FILTER, minFilter);
        textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_MAG_FILTER, sampler.magFilter() == ChaosGpuSampler.Filter.LINEAR ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        int wrap = sampler.wrap() == ChaosGpuSampler.Wrap.REPEAT ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
        textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_WRAP_S, wrap);
        if (target != GL11.GL_TEXTURE_1D) textureParameter(glTexture, isDirect, GL11.GL_TEXTURE_WRAP_T, wrap);
        if (target == GL12.GL_TEXTURE_3D) textureParameter(glTexture, isDirect, GL12.GL_TEXTURE_WRAP_R, wrap);
        if (glTexture.format != null && glTexture.format.isDepth()) {
            textureParameter(glTexture, isDirect, GL14.GL_TEXTURE_COMPARE_MODE, sampler.compareLessEqual() ? GL30.GL_COMPARE_REF_TO_TEXTURE : GL11.GL_NONE);
            textureParameter(glTexture, isDirect, GL14.GL_TEXTURE_COMPARE_FUNC, GL11.GL_LEQUAL);
        }
        if (!isDirect) GL11.glBindTexture(target, previous);
        glTexture.appliedSampler = glTexture.owned ? sampler : null;
    }

    private static void textureParameter(ChaosGlTexture texture, boolean isDirect, int name, int value) {
        if (isDirect) GL45C.glTextureParameteri(texture.id, name, value);
        else GL11.glTexParameteri(texture.target, name, value);
    }

    @Override
    public void generateMipmaps(ChaosGpuTexture texture) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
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
    public ChaosGpuRenderTarget createRenderTarget(String label, ChaosGpuTexture[] colorAttachments, ChaosGpuTexture depthAttachment) {
        int id = GL30.glGenFramebuffers();
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, id);
        ChaosGlTexture[] colors = new ChaosGlTexture[colorAttachments.length];
        int width = 0;
        int height = 0;
        for (int index = 0; index < colorAttachments.length; index++) {
            colors[index] = (ChaosGlTexture) gl(colorAttachments[index]);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + index, GL11.GL_TEXTURE_2D, colors[index].id, 0);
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
        for (ChaosGlTexture color : colors) color.renderTargets.add(target);
        if (depth != null) depth.renderTargets.add(target);
        return target;
    }

    static int depthAttachment(ChaosGlTexture depth) {
        return depth.format == ChaosGpuTextureFormat.DEPTH24_STENCIL8 ? GL30.GL_DEPTH_STENCIL_ATTACHMENT : GL30.GL_DEPTH_ATTACHMENT;
    }

    @Override
    public ChaosGpuRenderTarget mainRenderTarget() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        ChaosGlTexture color = foreignTexture(main.getColorTextureId(), "main.color");
        color.width = main.width;
        color.height = main.height;
        color.format = ChaosGpuTextureFormat.RGBA8;
        color.isGameTarget = true;
        ChaosGlTexture depth = null;
        if (main.useDepth) {
            depth = foreignTexture(main.getDepthTextureId(), "main.depth");
            depth.width = main.width;
            depth.height = main.height;
            depth.format = ChaosGpuTextureFormat.DEPTH24_STENCIL8;
            depth.isGameTarget = true;
        }
        return new ChaosGlRenderTarget(this, "main", main.frameBufferId, new ChaosGlTexture[] {color}, depth, main.width, main.height, false);
    }

    @Override
    public void clearRenderTarget(ChaosGpuRenderTarget target, int attachment, float r, float g, float b, float a) {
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
    public void clearColorAttachments(ChaosGpuRenderTarget target, float[] rgba) {
        ChaosGlRenderTarget glTarget = (ChaosGlRenderTarget) gl(target);
        int count = glTarget.colors.length;
        boolean isDirect = hasDirectStateAccess();
        int previous = isDirect ? 0 : GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (!isDirect) GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, glTarget.id);
        if (glTarget.replaceDrawBuffers(sequentialAttachments(count))) {
            setSequentialDrawBuffers(glTarget.id, count, isDirect);
        }
        for (int attachment = 0; attachment < count; attachment++) {
            System.arraycopy(rgba, attachment * 4, this.clearValues, 0, 4);
            if (isDirect) GL45C.glClearNamedFramebufferfv(glTarget.id, GL11.GL_COLOR, attachment, this.clearValues);
            else GL30.glClearBufferfv(GL11.GL_COLOR, attachment, this.clearValues);
        }
        if (!isDirect) GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previous);
    }

    int[] sequentialAttachments(int count) {
        if (count >= this.sequentialAttachments.length) {
            this.sequentialAttachments = Arrays.copyOf(this.sequentialAttachments, count + 1);
        }
        int[] attachments = this.sequentialAttachments[count];
        if (attachments != null) return attachments;
        attachments = new int[count];
        for (int attachment = 0; attachment < count; attachment++) attachments[attachment] = attachment;
        this.sequentialAttachments[count] = attachments;
        return attachments;
    }

    private static void setSequentialDrawBuffers(int framebuffer, int count, boolean isDirect) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer buffers = stack.mallocInt(count);
            for (int attachment = 0; attachment < count; attachment++) {
                buffers.put(GL30.GL_COLOR_ATTACHMENT0 + attachment);
            }
            buffers.flip();
            if (isDirect) GL45C.glNamedFramebufferDrawBuffers(framebuffer, buffers);
            else GL20.glDrawBuffers(buffers);
        }
    }

    @Override
    public void clearDepth(ChaosGpuRenderTarget target, float depth) {
        boolean isDirect = hasDirectStateAccess();
        int previous = isDirect ? 0 : GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (!isDirect) GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, id(target));
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        if (!depthMask) GL11.glDepthMask(true);
        this.clearDepthValue[0] = depth;
        if (isDirect) GL45C.glClearNamedFramebufferfv(id(target), GL11.GL_DEPTH, 0, this.clearDepthValue);
        else GL30.glClearBufferfv(GL11.GL_DEPTH, 0, this.clearDepthValue);
        if (!depthMask) GL11.glDepthMask(false);
        if (!isDirect) GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previous);
    }

    @Override
    public void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target) {
        ChaosGlTexture from = (ChaosGlTexture) gl(source);
        ChaosGlTexture to = (ChaosGlTexture) gl(target);
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL43 || caps.GL_ARB_copy_image) {
            GL43.glCopyImageSubData(from.id, from.target, 0, 0, 0, 0, to.id, to.target, 0, 0, 0, 0, Math.min(from.width, to.width), Math.min(from.height, to.height), 1);
            return;
        }
        blit(from, to, from.format != null && from.format.isDepth() ? GL11.GL_DEPTH_BUFFER_BIT : GL11.GL_COLOR_BUFFER_BIT, false);
    }

    @Override
    public void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target, int x, int y, int width, int height) {
        ChaosGlTexture from = (ChaosGlTexture) gl(source);
        ChaosGlTexture to = (ChaosGlTexture) gl(target);
        int left = Math.max(x, 0);
        int bottom = Math.max(y, 0);
        int right = Math.min(x + width, Math.min(from.width, to.width));
        int top = Math.min(y + height, Math.min(from.height, to.height));
        if (right <= left || top <= bottom) return;
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL43 || caps.GL_ARB_copy_image) {
            GL43.glCopyImageSubData(from.id, from.target, 0, left, bottom, 0, to.id, to.target, 0, left, bottom, 0, right - left, top - bottom, 1);
            return;
        }
        blit(from, to, from.format != null && from.format.isDepth() ? GL11.GL_DEPTH_BUFFER_BIT : GL11.GL_COLOR_BUFFER_BIT, false, left, bottom, right, top, left, bottom, right, top);
    }

    @Override
    public void readTexture(ChaosGpuTexture texture, FloatBuffer destination) {
        ChaosGlTexture glTexture = (ChaosGlTexture) gl(texture);
        ChaosGpuTextureFormat format = glTexture.format;
        int texels = glTexture.width * glTexture.height;
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, glTexture.id);
        if (format != null && format.isDepth()) {
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, destination);
            int base = destination.position();
            for (int texel = texels - 1; texel >= 0; texel--) {
                float depth = destination.get(base + texel);
                destination
                        .put(base + texel * 4, depth)
                        .put(base + texel * 4 + 1, 0.0f)
                        .put(base + texel * 4 + 2, 0.0f)
                        .put(base + texel * 4 + 3, 1.0f);
            }
        } else if (format != null && format.isInteger()) {
            IntBuffer values = MemoryUtil.memIntBuffer(MemoryUtil.memAddress(destination), texels * 4);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA_INTEGER, GL11.GL_INT, values);
            for (int index = 0; index < texels * 4; index++) {
                destination.put(destination.position() + index, values.get(index));
            }
        } else {
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_FLOAT, destination);
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        ChaosGlDebug.check("ChaosGlExecutor.readTexture." + glTexture.label);
    }

    @Override
    public void copyDepth(ChaosGpuRenderTarget source, ChaosGpuRenderTarget target) {
        ChaosGlRenderTarget from = (ChaosGlRenderTarget) gl(source);
        ChaosGlRenderTarget to = (ChaosGlRenderTarget) gl(target);
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.id);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.id);
        GL30.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    @Override
    public void blitColor(ChaosGpuRenderTarget source, int sourceAttachment, ChaosGpuRenderTarget target, int targetAttachment, boolean linear) {
        ChaosGlRenderTarget from = (ChaosGlRenderTarget) gl(source);
        ChaosGlRenderTarget to = (ChaosGlRenderTarget) gl(target);
        if (hasDirectStateAccess()) {
            GL45C.glNamedFramebufferReadBuffer(from.id, GL30.GL_COLOR_ATTACHMENT0 + sourceAttachment);
            GL45C.glNamedFramebufferDrawBuffer(to.id, GL30.GL_COLOR_ATTACHMENT0 + targetAttachment);
            GL45C.glBlitNamedFramebuffer(from.id, to.id, 0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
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
        GL30.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        to.forgetDrawBuffers();
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    private void blit(ChaosGlTexture from, ChaosGlTexture to, int mask, boolean linear) {
        blit(from, to, mask, linear, 0, 0, from.width, from.height, 0, 0, to.width, to.height);
    }

    private void blit(ChaosGlTexture from, ChaosGlTexture to, int mask, boolean linear, int sourceX0, int sourceY0, int sourceX1, int sourceY1, int targetX0, int targetY0, int targetX1, int targetY1) {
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
        GL30.glBlitFramebuffer(sourceX0, sourceY0, sourceX1, sourceY1, targetX0, targetY0, targetX1, targetY1, mask, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, 0, 0);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, 0, 0);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    @Override
    public ChaosGpuTexture minecraftTexture(ResourceLocation location) {
        int id = Minecraft.getInstance().getTextureManager().getTexture(location).getId();
        ChaosGlTexture cached = this.foreignTextures.get(id);
        if (cached != null && !cached.isClosed()) return cached;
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

    /** The game is deleting texture {@code id}: framebuffers that attach it go, and the name stops counting as a main target until {@link #mainRenderTarget} wraps it again. */
    void forgetDeletedHostTexture(int id) {
        ChaosGlTexture wrapper = this.foreignTextures.get(id);
        if (wrapper != null) wrapper.isGameTarget = false;
        this.framebuffers.forgetHostTexture(id);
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
        int type = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);
        if (type != GL11.GL_TEXTURE) return null;
        int id = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
        if (id == 0) return null;
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        boolean compare = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE) != GL11.GL_NONE;
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        ChaosGlTexture texture = foreignTexture(id, "depth");
        texture.width = width;
        texture.height = height;
        return new ChaosGpuDepthTarget(texture, width, height, compare, false);
    }

    @Override
    public ChaosGpuVertexInput createVertexInput(ChaosGpuVertexInputDescriptor descriptor) {
        ChaosGlVertexInput input = new ChaosGlVertexInput(this, descriptor, GL30.glGenVertexArrays());
        for (ChaosGpuVertexAttribute attribute : descriptor.attributes()) {
            ChaosGlBuffer buffer = gl(attribute.buffer());
            if (!buffer.dependents.contains(input)) buffer.dependents.add(input);
        }
        if (descriptor.indexBuffer() != null) {
            ChaosGlBuffer indices = gl(descriptor.indexBuffer());
            if (!indices.dependents.contains(input)) indices.dependents.add(input);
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
                GL30.glVertexAttribIPointer(attribute.location(), attribute.components(), glType(attribute.type()), attribute.stride(), attribute.offset());
            } else {
                GL20.glVertexAttribPointer(attribute.location(), attribute.components(), glType(attribute.type()), attribute.kind() == ChaosGpuVertexAttribute.Kind.NORMALIZED, attribute.stride(), attribute.offset());
            }
            if (attribute.divisor() != 0) {
                GLCapabilities caps = GL.getCapabilities();
                if (caps.OpenGL33) {
                    GL33.glVertexAttribDivisor(attribute.location(), attribute.divisor());
                } else if (caps.GL_ARB_instanced_arrays) {
                    ARBInstancedArrays.glVertexAttribDivisorARB(attribute.location(), attribute.divisor());
                } else {
                    throw new IllegalStateException("Instanced vertex arrays are not supported by the current OpenGL context");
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
        // The caller waits anyway; a helper would add its queue and process start to the wait.
        return ChaosGlPendingPipeline.begin(this, this.programCache, null, descriptor).finish();
    }

    @Override
    public ChaosGpuPendingPipeline beginPipeline(ChaosGpuPipelineDescriptor descriptor) {
        return ChaosGlPendingPipeline.begin(this, this.programCache, this.compilePool, descriptor);
    }

    /**
     * Draws no vertices with every attribute the program reads enabled, which is enough for NVIDIA to finish the program
     * for later draws: attribute types, target formats and blending do not matter, but a draw without the attributes
     * leaves the first real draw a 15-70 ms recompile.
     */
    @Override
    public boolean prime(ChaosGpuPipeline pipeline) {
        ChaosGlPipeline glPipeline = (ChaosGlPipeline) gl(pipeline);
        ChaosGlProgram program = glPipeline.program;
        if (!program.needsFirstDraw) return false;
        program.needsFirstDraw = false;
        int previousVertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int vertexArray = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vertexArray);
        if (this.primeBuffer == 0) {
            this.primeBuffer = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.primeBuffer);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, 16, GL15.GL_STATIC_DRAW);
        } else {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.primeBuffer);
        }
        enableAttributes(program.id);
        ChaosGlInterop.useProgram(program.id);
        GL11.glDrawArrays(program.firstDrawMode, 0, 0);
        ChaosGlInterop.useProgram(0);
        GL30.glBindVertexArray(previousVertexArray);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
        GL30.glDeleteVertexArrays(vertexArray);
        ChaosGlDebug.check("ChaosGlExecutor.prime." + glPipeline.label);
        return true;
    }

    /** Points every attribute the program reads at the bound array buffer, in the bound vertex array. */
    private static void enableAttributes(int program) {
        int count = GL20.glGetProgrami(program, GL20.GL_ACTIVE_ATTRIBUTES);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer size = stack.mallocInt(1);
            IntBuffer type = stack.mallocInt(1);
            for (int index = 0; index < count; index++) {
                int location = GL20.glGetAttribLocation(program, GL20.glGetActiveAttrib(program, index, size, type));
                if (location < 0) continue;
                int components = attributeComponents(type.get(0));
                if (isIntegerAttribute(type.get(0))) GL30.glVertexAttribIPointer(location, components, GL11.GL_INT, 0, 0L);
                else GL20.glVertexAttribPointer(location, components, GL11.GL_FLOAT, false, 0, 0L);
                GL20.glEnableVertexAttribArray(location);
            }
        }
    }

    private static int attributeComponents(int type) {
        return switch (type) {
            case GL11.GL_FLOAT, GL11.GL_INT, GL11.GL_UNSIGNED_INT -> 1;
            case GL20.GL_FLOAT_VEC2, GL20.GL_INT_VEC2, GL30.GL_UNSIGNED_INT_VEC2 -> 2;
            case GL20.GL_FLOAT_VEC3, GL20.GL_INT_VEC3, GL30.GL_UNSIGNED_INT_VEC3 -> 3;
            default -> 4;
        };
    }

    private static boolean isIntegerAttribute(int type) {
        return switch (type) {
            case GL11.GL_INT, GL20.GL_INT_VEC2, GL20.GL_INT_VEC3, GL20.GL_INT_VEC4, GL11.GL_UNSIGNED_INT, GL30.GL_UNSIGNED_INT_VEC2, GL30.GL_UNSIGNED_INT_VEC3, GL30.GL_UNSIGNED_INT_VEC4 -> true;
            default -> false;
        };
    }

    @Override
    public ChaosGpuRenderPass beginRenderPass(String label) {
        return this.renderPass.begin(label);
    }

    @Override
    public ChaosGpuRenderPass beginRenderPass(ChaosGpuRenderPassDescriptor descriptor) {
        return this.renderPass.begin(descriptor, this.framebuffers);
    }

    @Override
    public ChaosGpuComputePass beginComputePass(String label) {
        return this.computePass.begin(label);
    }

    @Override
    public void bindHost(ChaosGpuBindings bindings) {
        ChaosGpuCommandCounter counter = this.commandCounter;
        if (counter != null) counter.countResourceBinds(bindings.size());
        ChaosGlPass.applyBindings(this, bindings);
    }

    void bindUniformBuffer(int slot, int buffer) {
        if (slot < UNIFORM_BUFFER_SLOTS) {
            if (buffer != 0 && this.boundUniformBuffers[slot] == buffer) return;
            this.boundUniformBuffers[slot] = buffer;
            this.hasCachedBindings = true;
        }
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, slot, buffer);
    }

    void bindUniformBuffer(int slot, int buffer, long offset, long size) {
        if (slot < UNIFORM_BUFFER_SLOTS) this.boundUniformBuffers[slot] = 0;
        GL30.glBindBufferRange(GL31.GL_UNIFORM_BUFFER, slot, buffer, offset, size);
    }

    boolean isRawTextureBound(int unit, int kind, int texture) {
        return texture != 0 && unit < RAW_TEXTURE_UNITS && this.boundRawTextures[unit * RAW_TEXTURE_KINDS + kind] == texture;
    }

    void rememberRawTexture(int unit, int kind, int texture) {
        if (unit >= RAW_TEXTURE_UNITS) return;
        this.boundRawTextures[unit * RAW_TEXTURE_KINDS + kind] = texture;
        this.hasCachedBindings = true;
    }

    private void forgetCachedBindings() {
        if (!this.hasCachedBindings) return;
        Arrays.fill(this.boundUniformBuffers, 0);
        Arrays.fill(this.boundRawTextures, 0);
        this.hasCachedBindings = false;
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
        if (barriers != 0 && supports(ChaosGpuFeature.MEMORY_BARRIER)) GL42.glMemoryBarrier(glBarriers(barriers));
    }

    @Override
    public void transition(ChaosGpuResource resource, ChaosGpuAccess from, ChaosGpuAccess to) {
        barriers(ChaosGlTransitions.memoryBarrierBits(from, to, resource instanceof ChaosGpuBuffer), ChaosGlTransitions.needsTextureBarrier(from, to));
    }

    @Override
    public void transition(ChaosGpuTransitions transitions) {
        int bits = 0;
        boolean textureBarrier = false;
        for (int index = 0; index < transitions.size(); index++) {
            ChaosGpuAccess from = transitions.from(index);
            ChaosGpuAccess to = transitions.to(index);
            bits |= ChaosGlTransitions.memoryBarrierBits(from, to, transitions.resource(index) instanceof ChaosGpuBuffer);
            textureBarrier |= ChaosGlTransitions.needsTextureBarrier(from, to);
        }
        barriers(bits, textureBarrier);
    }

    private void barriers(int memoryBarrierBits, boolean textureBarrier) {
        if (memoryBarrierBits != 0 && supports(ChaosGpuFeature.MEMORY_BARRIER)) GL42.glMemoryBarrier(memoryBarrierBits);
        if (!textureBarrier) return;
        GLCapabilities caps = GL.getCapabilities();
        if (caps.OpenGL45 || caps.GL_ARB_texture_barrier) GL45C.glTextureBarrier();
        else if (caps.GL_NV_texture_barrier) NVTextureBarrier.glTextureBarrierNV();
    }

    @Override
    public void finish() {
        GL11.glFinish();
    }

    @Override
    public void captureHostState(ChaosGpuHostState state, int parts) {
        state.parts(parts);
        if ((parts & ChaosGpuHostState.PIPELINE) != 0) state.value(0, GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM));
        if ((parts & ChaosGpuHostState.VERTEX_INPUT) != 0) {
            state.value(1, ChaosGlDebug.captureVertexArrayBinding("ChaosGlExecutor.captureHostState"));
        }
        if ((parts & ChaosGpuHostState.TEXTURE_UNIT) != 0) state.value(2, activeUnit());
        if ((parts & ChaosGpuHostState.FRAMEBUFFER) != 0) {
            state.value(3, GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING));
        }
        if ((parts & ChaosGpuHostState.RENDER_STATE) != 0) captureRenderState(state);
    }

    @Override
    public void restoreHostState(ChaosGpuHostState state) {
        releaseSamplers();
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
        if ((parts & ChaosGpuHostState.RESET_BINDINGS) != 0) resetHostBindings();
        if ((parts & ChaosGpuHostState.FRAMEBUFFER) != 0) {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, state.value(3));
        }
        if ((parts & ChaosGpuHostState.RENDER_STATE) != 0) restoreRenderState(state);
    }

    private void resetHostBindings() {
        ChaosGlInterop.useProgram(0);
        ChaosGlInterop.forgetBoundPipeline();
        this.renderPass.forgetFullscreenVertexArray();
        GlStateManager._glBindVertexArray(0);
        BufferUploader.invalidate();
    }

    private static void captureRenderState(ChaosGpuHostState state) {
        state.value(DEPTH_TEST_VALUE, ChaosGlStateTracker.depthTest() ? 1 : 0);
        state.value(DEPTH_MASK_VALUE, ChaosGlStateTracker.depthMask() ? 1 : 0);
        state.value(DEPTH_FUNC_VALUE, ChaosGlStateTracker.depthFunc());
        state.value(CULL_VALUE, ChaosGlStateTracker.cull() ? 1 : 0);
        state.value(CULL_FACE_VALUE, ChaosGlStateTracker.cullFace());
        state.value(BLEND_VALUE, ChaosGlStateTracker.blend() ? 1 : 0);
        state.value(BLEND_SRC_RGB_VALUE, ChaosGlStateTracker.blendSrcRgb());
        state.value(BLEND_DST_RGB_VALUE, ChaosGlStateTracker.blendDstRgb());
        state.value(BLEND_SRC_ALPHA_VALUE, ChaosGlStateTracker.blendSrcAlpha());
        state.value(BLEND_DST_ALPHA_VALUE, ChaosGlStateTracker.blendDstAlpha());
        state.value(SCISSOR_VALUE, ChaosGlStateTracker.scissor() ? 1 : 0);
        state.value(VIEWPORT_VALUE, ChaosGlStateTracker.viewportX());
        state.value(VIEWPORT_VALUE + 1, ChaosGlStateTracker.viewportY());
        state.value(VIEWPORT_VALUE + 2, ChaosGlStateTracker.viewportWidth());
        state.value(VIEWPORT_VALUE + 3, ChaosGlStateTracker.viewportHeight());
        state.value(CLIP_ORIGIN_VALUE, ChaosGlStateTracker.clipOrigin());
        state.value(CLIP_DEPTH_VALUE, ChaosGlStateTracker.clipDepthMode());
    }

    private static void restoreRenderState(ChaosGpuHostState state) {
        ChaosGlStateTracker.dropIndexedBlends();
        if (state.value(DEPTH_TEST_VALUE) != 0) RenderSystem.enableDepthTest();
        else RenderSystem.disableDepthTest();
        RenderSystem.depthMask(state.value(DEPTH_MASK_VALUE) != 0);
        RenderSystem.depthFunc(state.value(DEPTH_FUNC_VALUE));
        if (state.value(CULL_VALUE) != 0) RenderSystem.enableCull();
        else RenderSystem.disableCull();
        ChaosGlStateTracker.cullFace(state.value(CULL_FACE_VALUE));
        if (state.value(BLEND_VALUE) != 0) RenderSystem.enableBlend();
        else RenderSystem.disableBlend();
        RenderSystem.blendFuncSeparate(state.value(BLEND_SRC_RGB_VALUE), state.value(BLEND_DST_RGB_VALUE), state.value(BLEND_SRC_ALPHA_VALUE), state.value(BLEND_DST_ALPHA_VALUE));
        if (state.value(SCISSOR_VALUE) != 0) GlStateManager._enableScissorTest();
        else GlStateManager._disableScissorTest();
        RenderSystem.viewport(state.value(VIEWPORT_VALUE), state.value(VIEWPORT_VALUE + 1), state.value(VIEWPORT_VALUE + 2), state.value(VIEWPORT_VALUE + 3));
        ChaosGlStateTracker.clipControl(state.value(CLIP_ORIGIN_VALUE), state.value(CLIP_DEPTH_VALUE));
    }

    @Override
    public void releaseVertexInput() {
        this.renderPass.releaseFullscreenVertexArray();
    }

    /** Also unbinds sampler objects bound through {@link #bindHost}; they would override the host's own texture state. */
    @Override
    public void forgetHostBindings() {
        releaseSamplers();
        forgetCachedBindings();
    }

    @Override
    public void endFrame() {
        this.deletions.endFrame();
        releaseSamplers();
        forgetCachedBindings();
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
            case UNSIGNED_SHORT -> GL11.GL_UNSIGNED_SHORT;
            case UNSIGNED_BYTE -> GL11.GL_UNSIGNED_BYTE;
            case SIGNED_INT -> GL11.GL_INT;
            case UNSIGNED_INT -> GL11.GL_UNSIGNED_INT;
        };
    }

    static int glPrimitive(ChaosGpuPrimitive primitive) {
        return switch (primitive) {
            case POINTS -> GL11.GL_POINTS;
            case LINES -> GL11.GL_LINES;
            case LINE_STRIP -> GL11.GL_LINE_STRIP;
            case TRIANGLES -> GL11.GL_TRIANGLES;
            case TRIANGLE_STRIP -> GL11.GL_TRIANGLE_STRIP;
            case TRIANGLE_FAN -> GL11.GL_TRIANGLE_FAN;
        };
    }

    static int glTextureFormat(ChaosGpuTextureFormat format) {
        return ChaosGlTextureFormats.internal(format);
    }

    static int glBarriers(int barriers) {
        int bits = 0;
        if ((barriers & ChaosGpuBarrier.SHADER_STORAGE) != 0) bits |= GL43.GL_SHADER_STORAGE_BARRIER_BIT;
        if ((barriers & ChaosGpuBarrier.COMMAND) != 0) bits |= GL42.GL_COMMAND_BARRIER_BIT;
        if ((barriers & ChaosGpuBarrier.VERTEX_ATTRIB) != 0) bits |= GL42.GL_VERTEX_ATTRIB_ARRAY_BARRIER_BIT;
        if ((barriers & ChaosGpuBarrier.TEXTURE_FETCH) != 0) bits |= GL42.GL_TEXTURE_FETCH_BARRIER_BIT;
        if ((barriers & ChaosGpuBarrier.TEXTURE_UPDATE) != 0) bits |= GL42.GL_TEXTURE_UPDATE_BARRIER_BIT;
        if ((barriers & ChaosGpuBarrier.BUFFER_UPDATE) != 0) bits |= GL42.GL_BUFFER_UPDATE_BARRIER_BIT;
        if ((barriers & ChaosGpuBarrier.SHADER_IMAGE_ACCESS) != 0) bits |= GL42.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT;
        if ((barriers & ChaosGpuBarrier.TRANSFORM_FEEDBACK) != 0) bits |= GL42.GL_TRANSFORM_FEEDBACK_BARRIER_BIT;
        return bits;
    }

    static void drawInstanced(int mode, int first, int count, int instances) {
        if (GL.getCapabilities().OpenGL31) GL31.glDrawArraysInstanced(mode, first, count, instances);
        else ARBDrawInstanced.glDrawArraysInstancedARB(mode, first, count, instances);
    }

    private static String glString(int name) {
        String value = GL11.glGetString(name);
        return value == null ? "" : value;
    }
}

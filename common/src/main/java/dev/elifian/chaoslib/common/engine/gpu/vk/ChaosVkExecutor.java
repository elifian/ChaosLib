package dev.elifian.chaoslib.common.engine.gpu.vk;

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
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPendingPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTimer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlExecutor;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ClientOnly
public final class ChaosVkExecutor implements ChaosGpuExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");

    private static final int RETIRE_FRAMES = 8;

    final ChaosGlExecutor gl;
    ChaosVkDevice device;
    ChaosVkQueue queue;
    ChaosVkResources resources;
    private ChaosVkShaderCompiler compiler;
    private final ChaosVkComputePass computePass;
    private final Map<ChaosGpuPipeline, ChaosVkComputeProgram> programs = new IdentityHashMap<>();
    private final Map<ChaosGpuBuffer, ChaosVkSharedBuffer> shared = new IdentityHashMap<>();
    private final Map<ChaosGpuTexture, ChaosVkSharedImage> sharedImages = new IdentityHashMap<>();
    private final Map<ChaosGpuTexture, ChaosVkSharedImage> mirrors = new IdentityHashMap<>();
    private final Set<ChaosGpuTexture> unshareable = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<Retired> retired = new ArrayList<>();
    private long frame;
    private boolean closed;
    private boolean failed;
    boolean mirroring;

    private record Retired(long frame, Runnable release) {
    }

    ChaosVkExecutor(ChaosGlExecutor gl) {
        this.gl = gl;
        this.computePass = new ChaosVkComputePass(this);
    }

    boolean open() {
        if (this.device != null) {
            return true;
        }
        if (this.closed || this.failed) {
            return false;
        }
        ChaosVkDevice opened = null;
        try {
            opened = ChaosVkDevice.open();
            this.compiler = new ChaosVkShaderCompiler();
            this.queue = new ChaosVkQueue(opened);
            this.resources = new ChaosVkResources(opened, this.queue);
        } catch (ChaosVkException | RuntimeException | LinkageError | OutOfMemoryError failure) {
            this.failed = true;
            if (this.resources != null) {
                this.resources.close();
            }
            if (this.queue != null) {
                this.queue.close();
            }
            if (this.compiler != null) {
                this.compiler.close();
            }
            if (opened != null) {
                opened.close();
            }
            this.resources = null;
            this.queue = null;
            this.compiler = null;
            LOGGER.warn("[ChaosLib Vulkan] staying on OpenGL: {}", failure.getMessage(), failure);
            return false;
        }
        this.device = opened;
        this.gl.onExternalUse(this::beforeOpenGlUse);
        LOGGER.info("[ChaosLib Vulkan] compute runs on {} through {}", opened.name,
                opened.asyncQueue ? "an async compute queue" : "the graphics queue");
        return true;
    }

    ChaosVkComputeProgram program(ChaosGpuPipeline pipeline) {
        if (pipeline == null || !open()) {
            return null;
        }
        ChaosVkComputeProgram program = this.programs.get(pipeline);
        if (program == null && !this.programs.containsKey(pipeline)) {
            program = createVulkanTwin(pipeline);
            this.programs.put(pipeline, program);
        }
        return program;
    }

    ChaosVkSharedBuffer share(ChaosGpuBuffer buffer) {
        ChaosVkSharedBuffer storage = this.shared.get(buffer);
        if (storage != null || buffer.isClosed()) {
            return storage;
        }
        try {
            storage = ChaosVkSharedBuffer.create(this.device, Math.max(buffer.size(), 16L));
        } catch (ChaosVkException failure) {
            LOGGER.warn("[ChaosLib Vulkan] {} stays OpenGL-only: {}", buffer.label(), failure.getMessage());
            return null;
        }
        this.gl.adoptBufferStorage(buffer, storage.glBuffer, buffer.size(), buffer.size());
        this.shared.put(buffer, storage);
        this.gl.setExternal(buffer, true);
        return storage;
    }

    ChaosVkSharedBuffer sharedStorage(ChaosGpuBuffer buffer) {
        return this.shared.get(buffer);
    }

    ChaosVkSharedImage shareTexture(ChaosGpuTexture texture) {
        ChaosVkSharedImage storage = this.sharedImages.get(texture);
        if (storage != null || this.unshareable.contains(texture)) {
            return storage;
        }
        ChaosGpuTextureFormat format = ChaosGlInterop.ownedTexture2DFormat(texture);
        if (format == null) {
            return null;
        }
        try {
            storage = ChaosVkSharedImage.create(this.device, format, texture.width(), texture.height(),
                    ChaosGlInterop.textureLevels(texture));
        } catch (ChaosVkException failure) {
            LOGGER.warn("[ChaosLib Vulkan] {} stays OpenGL-only: {}", texture.label(), failure.getMessage());
            this.unshareable.add(texture);
            return null;
        }
        this.gl.adoptTextureStorage(texture, storage.glTexture);
        this.sharedImages.put(texture, storage);
        this.gl.setExternal(texture, true);
        return storage;
    }

    ChaosVkSharedImage sampledImage(ChaosGpuTexture texture) {
        if (!ChaosGlInterop.isRenderTarget(texture) || this.sharedImages.containsKey(texture)) {
            return shareTexture(texture);
        }
        ChaosVkSharedImage mirror = this.mirrors.get(texture);
        if (mirror == null) {
            ChaosGpuTextureFormat format = ChaosGlInterop.ownedTexture2DFormat(texture);
            if (format == null || this.unshareable.contains(texture)) {
                return null;
            }
            try {
                mirror = ChaosVkSharedImage.create(this.device, format, texture.width(), texture.height(),
                        ChaosGlInterop.textureLevels(texture));
            } catch (ChaosVkException failure) {
                LOGGER.warn("[ChaosLib Vulkan] {} stays OpenGL-only: {}", texture.label(),
                        failure.getMessage());
                this.unshareable.add(texture);
                return null;
            }
            this.mirrors.put(texture, mirror);
        }
        if (!this.queue.isHeldByRecording(mirror)) {
            this.queue.release(mirror);
            ChaosGlInterop.copyTexture(texture, mirror.glTexture);
        }
        return mirror;
    }

    ChaosVkSharedImage sharedImage(ChaosGpuTexture texture) {
        return this.sharedImages.get(texture);
    }

    private void beforeOpenGlUse(ChaosGpuResource resource) {
        if (this.mirroring) {
            return;
        }
        ChaosVkShared storage = resource instanceof ChaosGpuBuffer buffer ? this.shared.get(buffer)
                : resource instanceof ChaosGpuTexture texture ? this.sharedImages.get(texture) : null;
        if (storage != null) {
            this.queue.release(storage);
        }
    }

    private void flushVulkan() {
        if (this.closed || this.device == null) {
            return;
        }
        this.queue.submit();
        this.queue.await();
    }

    void close() {
        if (this.device == null) {
            this.closed = true;
            return;
        }
        flushVulkan();
        this.closed = true;
        this.gl.onExternalUse(null);
        this.shared.forEach((buffer, storage) -> {
            if (!buffer.isClosed()) {
                this.gl.resizeBuffer(buffer, buffer.size(), buffer.size());
                this.gl.setExternal(buffer, false);
            }
        });
        this.sharedImages.forEach((texture, image) -> {
            if (!texture.isClosed()) {
                this.gl.ownTextureStorage(texture);
                this.gl.setExternal(texture, false);
            }
        });
        this.gl.flushDeletions();
        GL11.glFinish();
        this.queue.close();
        this.retired.forEach(entry -> entry.release().run());
        this.retired.clear();
        this.shared.values().forEach(storage -> storage.destroy(this.device));
        this.sharedImages.values().forEach(image -> image.destroy(this.device));
        this.mirrors.values().forEach(mirror -> {
            GL11.glDeleteTextures(mirror.glTexture);
            mirror.destroy(this.device);
        });
        this.programs.values().forEach(program -> {
            if (program != null) {
                program.destroy(this.device);
            }
        });
        this.shared.clear();
        this.sharedImages.clear();
        this.mirrors.clear();
        this.unshareable.clear();
        this.programs.clear();
        this.resources.close();
        this.compiler.close();
        this.device.close();
    }

    private void retire(ChaosVkSharedBuffer storage) {
        this.queue.release(storage);
        List<Long> views = this.resources.detach(storage);
        this.retired.add(new Retired(this.frame, () -> {
            views.forEach(this.resources::destroyView);
            storage.destroy(this.device);
        }));
    }

    public boolean isOpen() {
        return this.device != null;
    }

    public boolean usesAsyncQueue() {
        return this.device != null && this.device.asyncQueue;
    }

    @Override
    public String name() {
        return "vulkan";
    }

    @Override
    public ChaosGpuExecutor unwrap() {
        return this.gl;
    }

    @Override
    public boolean supports(ChaosGpuFeature feature) {
        return this.gl.supports(feature);
    }

    @Override
    public String vendor() {
        return this.gl.vendor();
    }

    @Override
    public String renderer() {
        return this.gl.renderer();
    }

    @Override
    public String version() {
        return this.gl.version();
    }

    @Override
    public int maxVertexTextureUnits() {
        return this.gl.maxVertexTextureUnits();
    }

    @Override
    public int maxTextureSize() {
        return this.gl.maxTextureSize();
    }

    @Override
    public boolean isColorRenderable(ChaosGpuTextureFormat format) {
        return this.gl.isColorRenderable(format);
    }

    @Override
    public ChaosGpuBuffer createBuffer(String label, long bytes, ChaosGpuBufferUsage usage) {
        return this.gl.createBuffer(label, bytes, usage);
    }

    @Override
    public ChaosGpuBuffer createBuffer(String label, ByteBuffer data, ChaosGpuBufferUsage usage) {
        return this.gl.createBuffer(label, data, usage);
    }

    @Override
    public boolean resizeBuffer(ChaosGpuBuffer buffer, long bytes, long preservedBytes) {
        ChaosVkSharedBuffer previous = this.shared.get(buffer);
        if (previous == null) {
            return this.gl.resizeBuffer(buffer, bytes, preservedBytes);
        }
        ChaosVkSharedBuffer replacement;
        try {
            replacement = ChaosVkSharedBuffer.create(this.device, Math.max(bytes, 16L));
        } catch (ChaosVkException failure) {
            LOGGER.warn("[ChaosLib Vulkan] resizing {} failed: {}", buffer.label(), failure.getMessage());
            return false;
        }
        this.gl.adoptBufferStorage(buffer, replacement.glBuffer, bytes, preservedBytes);
        this.shared.put(buffer, replacement);
        retire(previous);
        return true;
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, ByteBuffer data) {
        this.gl.writeBuffer(buffer, byteOffset, data);
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, IntBuffer data) {
        this.gl.writeBuffer(buffer, byteOffset, data);
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, FloatBuffer data) {
        this.gl.writeBuffer(buffer, byteOffset, data);
    }

    @Override
    public void readBuffer(ChaosGpuBuffer buffer, long byteOffset, ByteBuffer destination) {
        this.gl.readBuffer(buffer, byteOffset, destination);
    }

    @Override
    public void readBuffer(ChaosGpuBuffer buffer, long byteOffset, IntBuffer destination) {
        this.gl.readBuffer(buffer, byteOffset, destination);
    }

    @Override
    public void readBuffer(ChaosGpuBuffer buffer, long byteOffset, FloatBuffer destination) {
        this.gl.readBuffer(buffer, byteOffset, destination);
    }

    @Override
    public void copyBuffer(ChaosGpuBuffer source, ChaosGpuBuffer target, long sourceOffset, long targetOffset,
                           long bytes) {
        this.gl.copyBuffer(source, target, sourceOffset, targetOffset, bytes);
    }

    @Override
    public void clearBuffer(ChaosGpuBuffer buffer) {
        this.gl.clearBuffer(buffer);
    }

    @Override
    public ChaosGpuTexture createTextureBuffer(String label, ChaosGpuBuffer buffer,
                                               ChaosGpuTextureBufferFormat format) {
        return this.gl.createTextureBuffer(label, buffer, format);
    }

    @Override
    public void retargetTextureBuffer(ChaosGpuTexture texture, ChaosGpuBuffer buffer,
                                      ChaosGpuTextureBufferFormat format) {
        this.gl.retargetTextureBuffer(texture, buffer, format);
    }

    @Override
    public ChaosGpuTexture createTexture1D(String label, ChaosGpuTextureFormat format, int width) {
        return this.gl.createTexture1D(label, format, width);
    }

    @Override
    public ChaosGpuTexture createTexture2D(String label, ChaosGpuTextureFormat format, int width, int height,
                                           int levels) {
        return this.gl.createTexture2D(label, format, width, height, levels);
    }

    @Override
    public ChaosGpuTexture createTexture3D(String label, ChaosGpuTextureFormat format, int width, int height,
                                           int depth) {
        return this.gl.createTexture3D(label, format, width, height, depth);
    }

    @Override
    public void writeTexture1D(ChaosGpuTexture texture, int x, int width, ChaosGpuTextureFormat format,
                               ByteBuffer data) {
        this.gl.writeTexture1D(texture, x, width, format, data);
    }

    @Override
    public void writeTexture2D(ChaosGpuTexture texture, int x, int y, int width, int height,
                               ChaosGpuTextureFormat format, ByteBuffer data) {
        this.gl.writeTexture2D(texture, x, y, width, height, format, data);
    }

    @Override
    public void writeTexture3D(ChaosGpuTexture texture, int x, int y, int z, int width, int height, int depth,
                               ChaosGpuTextureFormat format, ByteBuffer data) {
        this.gl.writeTexture3D(texture, x, y, z, width, height, depth, format, data);
    }

    @Override
    public void setSampler(ChaosGpuTexture texture, ChaosGpuSampler sampler) {
        this.gl.setSampler(texture, sampler);
    }

    @Override
    public void generateMipmaps(ChaosGpuTexture texture) {
        this.gl.generateMipmaps(texture);
    }

    @Override
    public ChaosGpuRenderTarget createRenderTarget(String label, ChaosGpuTexture[] colorAttachments,
                                                   ChaosGpuTexture depthAttachment) {
        return this.gl.createRenderTarget(label, colorAttachments, depthAttachment);
    }

    @Override
    public ChaosGpuRenderTarget mainRenderTarget() {
        return this.gl.mainRenderTarget();
    }

    @Override
    public void clearRenderTarget(ChaosGpuRenderTarget target, int attachment, float r, float g, float b, float a) {
        this.gl.clearRenderTarget(target, attachment, r, g, b, a);
    }

    @Override
    public void clearDepth(ChaosGpuRenderTarget target, float depth) {
        this.gl.clearDepth(target, depth);
    }

    @Override
    public void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target) {
        this.gl.copyTexture(source, target);
    }

    @Override
    public void copyDepth(ChaosGpuRenderTarget source, ChaosGpuRenderTarget target) {
        this.gl.copyDepth(source, target);
    }

    @Override
    public void blitColor(ChaosGpuRenderTarget source, int sourceAttachment, ChaosGpuRenderTarget target,
                          int targetAttachment, boolean linear) {
        this.gl.blitColor(source, sourceAttachment, target, targetAttachment, linear);
    }

    @Override
    public ChaosGpuTexture minecraftTexture(ResourceLocation location) {
        return this.gl.minecraftTexture(location);
    }

    @Override
    public ChaosGpuTexture lightmapTexture() {
        return this.gl.lightmapTexture();
    }

    @Override
    public ChaosGpuHostGlobals hostGlobals() {
        return this.gl.hostGlobals();
    }

    @Override
    public ChaosGpuDepthTarget currentDepthTarget() {
        return this.gl.currentDepthTarget();
    }

    @Override
    public ChaosGpuVertexInput createVertexInput(ChaosGpuVertexInputDescriptor descriptor) {
        return this.gl.createVertexInput(descriptor);
    }

    @Override
    public ChaosGpuPipeline createPipeline(ChaosGpuPipelineDescriptor descriptor) {
        return this.gl.createPipeline(descriptor);
    }

    private ChaosVkComputeProgram createVulkanTwin(ChaosGpuPipeline pipeline) {
        String source = ChaosGlInterop.computeSource(pipeline);
        if (source == null || pipeline.isClosed() || ChaosGlInterop.id(pipeline) == 0) {
            return null;
        }
        try {
            return ChaosVkComputeProgram.create(this.device, this.compiler, ChaosGlInterop.id(pipeline),
                    pipeline.label(), source);
        } catch (ChaosVkGlslTranslator.UnsupportedShaderException failure) {
            LOGGER.info("[ChaosLib Vulkan] {} runs on OpenGL: {}", pipeline.label(), failure.getMessage());
        } catch (ChaosVkException failure) {
            LOGGER.warn("[ChaosLib Vulkan] {} failed to build for Vulkan: {}", pipeline.label(),
                    failure.getMessage());
        }
        return null;
    }

    @Override
    public ChaosGpuPendingPipeline beginPipeline(ChaosGpuPipelineDescriptor descriptor) {
        return this.gl.beginPipeline(descriptor);
    }

    @Override
    public ChaosGpuRenderPass beginRenderPass(String label) {
        return this.gl.beginRenderPass(label);
    }

    @Override
    public ChaosGpuComputePass beginComputePass(String label) {
        if (this.closed) {
            return this.gl.beginComputePass(label);
        }
        return this.computePass.begin(this.gl.beginComputePass(label));
    }

    @Override
    public void bindHost(ChaosGpuBindings bindings) {
        this.gl.bindHost(bindings);
    }

    @Override
    public ChaosGpuTimer createTimer(String label, int scopes, int markersPerFrame) {
        return this.gl.createTimer(label, scopes, markersPerFrame);
    }

    @Override
    public void countCommands(ChaosGpuCommandCounter counter) {
        this.gl.countCommands(counter);
    }

    @Override
    public void barrier(int barriers) {
        this.gl.barrier(barriers);
    }

    @Override
    public void finish() {
        flushVulkan();
        this.gl.finish();
    }

    @Override
    public void captureHostState(ChaosGpuHostState state, int parts) {
        this.gl.captureHostState(state, parts);
    }

    @Override
    public void restoreHostState(ChaosGpuHostState state) {
        this.gl.restoreHostState(state);
    }

    @Override
    public void releaseVertexInput() {
        this.gl.releaseVertexInput();
    }

    @Override
    public void endFrame() {
        if (this.closed || this.device == null) {
            this.gl.endFrame();
            return;
        }
        flushCompute();
        releaseClosed();
        this.gl.endFrame();
        this.frame++;
        Iterator<Retired> iterator = this.retired.iterator();
        while (iterator.hasNext()) {
            Retired entry = iterator.next();
            if (this.frame - entry.frame() > RETIRE_FRAMES) {
                entry.release().run();
                iterator.remove();
            }
        }
    }

    private void releaseClosed() {
        Iterator<Map.Entry<ChaosGpuBuffer, ChaosVkSharedBuffer>> buffers = this.shared.entrySet().iterator();
        while (buffers.hasNext()) {
            Map.Entry<ChaosGpuBuffer, ChaosVkSharedBuffer> entry = buffers.next();
            if (entry.getKey().isClosed()) {
                retire(entry.getValue());
                buffers.remove();
            }
        }
        Iterator<Map.Entry<ChaosGpuTexture, ChaosVkSharedImage>> images = this.sharedImages.entrySet().iterator();
        while (images.hasNext()) {
            Map.Entry<ChaosGpuTexture, ChaosVkSharedImage> entry = images.next();
            if (entry.getKey().isClosed()) {
                ChaosVkSharedImage image = entry.getValue();
                this.queue.release(image);
                this.retired.add(new Retired(this.frame, () -> image.destroy(this.device)));
                images.remove();
            }
        }
        Iterator<Map.Entry<ChaosGpuTexture, ChaosVkSharedImage>> mirrored = this.mirrors.entrySet().iterator();
        while (mirrored.hasNext()) {
            Map.Entry<ChaosGpuTexture, ChaosVkSharedImage> entry = mirrored.next();
            if (entry.getKey().isClosed()) {
                ChaosVkSharedImage mirror = entry.getValue();
                this.queue.release(mirror);
                this.retired.add(new Retired(this.frame, () -> {
                    GL11.glDeleteTextures(mirror.glTexture);
                    mirror.destroy(this.device);
                }));
                mirrored.remove();
            }
        }
        this.unshareable.removeIf(ChaosGpuTexture::isClosed);
        Iterator<Map.Entry<ChaosGpuPipeline, ChaosVkComputeProgram>> pipelines = this.programs.entrySet().iterator();
        while (pipelines.hasNext()) {
            Map.Entry<ChaosGpuPipeline, ChaosVkComputeProgram> entry = pipelines.next();
            if (entry.getKey().isClosed()) {
                ChaosVkComputeProgram program = entry.getValue();
                if (program != null) {
                    this.retired.add(new Retired(this.frame, () -> program.destroy(this.device)));
                }
                pipelines.remove();
            }
        }
    }

    @Override
    public void flushCompute() {
        if (!this.closed && this.device != null && this.queue.submit()) {
            GL11.glFlush();
        }
        this.gl.flushCompute();
    }

    @Override
    public void forgetHostBindings() {
        this.gl.forgetHostBindings();
    }

    @Override
    public void flushDeletions() {
        flushVulkan();
        this.gl.flushDeletions();
    }

    @Override
    public void checkErrors(String stage) {
        this.gl.checkErrors(stage);
    }

    @Override
    public boolean failIfErrored(String stage) {
        return this.gl.failIfErrored(stage);
    }
}

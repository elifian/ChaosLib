package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.3
//$$ import com.mojang.renderpearl.api.buffers.GpuBuffer;
//$$ import com.mojang.renderpearl.api.textures.GpuSampler;
//$$ import com.mojang.renderpearl.api.textures.GpuTextureView;
//#endif

@ClientOnly
public interface ChaosGpuExecutor {
    String name();

    default boolean isAvailable() {
        return true;
    }

    default ChaosGpuExecutor unwrap() {
        return this;
    }

    boolean supports(ChaosGpuFeature feature);

    String vendor();

    String renderer();

    String version();

    long videoMemoryTotalBytes();

    long videoMemoryFreeBytes();

    int maxVertexTextureUnits();

    int maxTextureSize();

    boolean isColorRenderable(ChaosGpuTextureFormat format);

    ChaosGpuBuffer createBuffer(String label, long bytes, ChaosGpuBufferUsage usage);

    ChaosGpuBuffer createBuffer(String label, ByteBuffer data, ChaosGpuBufferUsage usage);

    boolean resizeBuffer(ChaosGpuBuffer buffer, long bytes, long preservedBytes);

    void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, ByteBuffer data);

    void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, IntBuffer data);

    void writeBuffer(ChaosGpuBuffer buffer, long byteOffset, FloatBuffer data);

    void readBuffer(ChaosGpuBuffer buffer, long byteOffset, ByteBuffer destination);

    void readBuffer(ChaosGpuBuffer buffer, long byteOffset, IntBuffer destination);

    void readBuffer(ChaosGpuBuffer buffer, long byteOffset, FloatBuffer destination);

    void copyBuffer(ChaosGpuBuffer source, ChaosGpuBuffer target, long sourceOffset, long targetOffset, long bytes);

    void clearBuffer(ChaosGpuBuffer buffer);

    ChaosGpuTexture createTextureBuffer(String label, ChaosGpuBuffer buffer, ChaosGpuTextureBufferFormat format);

    void retargetTextureBuffer(ChaosGpuTexture texture, ChaosGpuBuffer buffer, ChaosGpuTextureBufferFormat format);

    ChaosGpuTexture createTexture1D(String label, ChaosGpuTextureFormat format, int width);

    ChaosGpuTexture createTexture2D(String label, ChaosGpuTextureFormat format, int width, int height, int levels);

    ChaosGpuTexture createTexture3D(String label, ChaosGpuTextureFormat format, int width, int height, int depth);

    void writeTexture1D(ChaosGpuTexture texture, int x, int width, ChaosGpuTextureFormat format, ByteBuffer data);

    void writeTexture2D(ChaosGpuTexture texture, int x, int y, int width, int height, ChaosGpuTextureFormat format, ByteBuffer data);

    void writeTexture3D(ChaosGpuTexture texture, int x, int y, int z, int width, int height, int depth, ChaosGpuTextureFormat format, ByteBuffer data);

    /** Creates a texture of any shape; array and cube textures need {@link ChaosGpuFeature#TEXTURE_2D_ARRAY} and {@link ChaosGpuFeature#TEXTURE_CUBE}. */
    @ChaosApi.Since("3.1.0")
    ChaosGpuTexture createTexture(ChaosGpuTextureDescriptor descriptor);

    /**
     * Creates a view of a texture made by {@link #createTexture(ChaosGpuTextureDescriptor)}. Without
     * {@link ChaosGpuFeature#TEXTURE_VIEW} only a view covering the whole texture with its own shape is possible and
     * anything else throws {@link UnsupportedOperationException}.
     */
    @ChaosApi.Since("3.1.0")
    ChaosGpuTexture createTextureView(ChaosGpuTexture texture, ChaosGpuTextureViewDescriptor descriptor);

    @ChaosApi.Since("3.1.0")
    ChaosGpuSamplerObject createSampler(ChaosGpuSamplerDescriptor descriptor);

    void setSampler(ChaosGpuTexture texture, ChaosGpuSampler sampler);

    void generateMipmaps(ChaosGpuTexture texture);

    ChaosGpuRenderTarget createRenderTarget(String label, ChaosGpuTexture[] colorAttachments, ChaosGpuTexture depthAttachment);

    ChaosGpuRenderTarget mainRenderTarget();

    void clearRenderTarget(ChaosGpuRenderTarget target, int attachment, float r, float g, float b, float a);

    @ChaosApi.Since("2.2.0")
    void clearColorAttachments(ChaosGpuRenderTarget target, float[] rgba);

    void clearDepth(ChaosGpuRenderTarget target, float depth);

    void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target);

    @ChaosApi.Since("2.2.0")
    void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target, int x, int y, int width, int height);

    void readTexture(ChaosGpuTexture texture, FloatBuffer destination);

    void copyDepth(ChaosGpuRenderTarget source, ChaosGpuRenderTarget target);

    void blitColor(ChaosGpuRenderTarget source, int sourceAttachment, ChaosGpuRenderTarget target, int targetAttachment, boolean linear);

    ChaosGpuTexture minecraftTexture(ResourceLocation location);

    ChaosGpuTexture lightmapTexture();

    ChaosGpuHostGlobals hostGlobals();

    ChaosGpuDepthTarget currentDepthTarget();

    ChaosGpuVertexInput createVertexInput(ChaosGpuVertexInputDescriptor descriptor);

    ChaosGpuPipeline createPipeline(ChaosGpuPipelineDescriptor descriptor);

    ChaosGpuPendingPipeline beginPipeline(ChaosGpuPipelineDescriptor descriptor);

    /**
     * Lets the driver finish a pipeline now instead of inside its first draw; call outside a pass. NVIDIA's OpenGL driver
     * finishes a program loaded from a binary that way, up to 100 ms for a large one. Vulkan pipelines are finished when
     * created.
     *
     * @return false when nothing was left to finish
     */
    @ChaosApi.Since("3.1.0")
    default boolean prime(ChaosGpuPipeline pipeline) {
        return false;
    }

    ChaosGpuRenderPass beginRenderPass(String label);

    /**
     * Begins a render pass drawing into the descriptor's attachments, with draw buffers 0..n-1 and the viewport set to
     * the attachment size. The pass owns its framebuffer: {@code setRenderTarget} and {@code setDrawBuffers} must not be
     * called on it. Backends cache the framebuffer per set of attachments until one of them closes.
     * <p>
     * On Vulkan this, a draw, a dispatch, a copy or a transition recorded while a Minecraft render pass is open ends
     * that pass's rendering; Minecraft's next command into it resumes it, loading its attachments and rebinding its
     * pipeline, buffers, scissor and push constants, so free steps can run between host batches without host state
     * capture.
     */
    @ChaosApi.Since("3.1.0")
    ChaosGpuRenderPass beginRenderPass(ChaosGpuRenderPassDescriptor descriptor);

    ChaosGpuComputePass beginComputePass(String label);

    void bindHost(ChaosGpuBindings bindings);

    ChaosGpuTimer createTimer(String label, int scopes, int markersPerFrame);

    void countCommands(ChaosGpuCommandCounter counter);

    void barrier(int barriers);

    /**
     * Declares that {@code resource}, last used as {@code from}, is next used as {@code to}, and makes the earlier
     * writes visible to that use, the host's included. Called outside passes; a backend emits nothing where its API
     * already orders the two. On Vulkan an open Minecraft render pass ends here and resumes, loading its attachments
     * and keeping its bound state, when Minecraft records into it next. On OpenGL an attachment write sampled next
     * also gets {@code glTextureBarrier} where available, for a texture still attached to the bound framebuffer.
     */
    @ChaosApi.Since("3.1.0")
    void transition(ChaosGpuResource resource, ChaosGpuAccess from, ChaosGpuAccess to);

    /** {@link #transition(ChaosGpuResource, ChaosGpuAccess, ChaosGpuAccess)} for every entry, as one barrier. */
    @ChaosApi.Since("3.1.0")
    void transition(ChaosGpuTransitions transitions);

    void finish();

    void captureHostState(ChaosGpuHostState state, int parts);

    void restoreHostState(ChaosGpuHostState state);

    void releaseVertexInput();

    void endFrame();

    void forgetHostBindings();

    void flushDeletions();

    void checkErrors(String stage);

    boolean failIfErrored(String stage);

//#if MC >= 26.3
    //$$ ChaosGpuBuffer foreignBuffer(GpuBuffer buffer);
//$$
    //$$ ChaosGpuTexture foreignTexture(GpuTextureView view);
//$$
    //$$ ChaosGpuTexture foreignTexture(GpuTextureView view, GpuSampler sampler);
//$$
    //$$ ChaosGpuTexture createHostTexture2D(String label, ChaosGpuTextureFormat format, int width, int height);
//$$
    //$$ /** Reports whether the texture wraps one of the game, or was created for it, so {@link #hostView(ChaosGpuTexture)} accepts it. */
    //$$ @ChaosApi.Since("3.1.0")
    //$$ boolean hasHostView(ChaosGpuTexture texture);
//$$
    //$$ /** @throws IllegalArgumentException for a texture without a host view */
    //$$ GpuTextureView hostView(ChaosGpuTexture texture);
//$$
    //$$ GpuBuffer hostView(ChaosGpuBuffer buffer);
//#endif
}

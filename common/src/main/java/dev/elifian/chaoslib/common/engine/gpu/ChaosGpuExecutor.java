package dev.elifian.chaoslib.common.engine.gpu;

//#if MC >= 26.3
//$$ import com.mojang.renderpearl.api.buffers.GpuBuffer;
//$$ import com.mojang.renderpearl.api.textures.GpuSampler;
//$$ import com.mojang.renderpearl.api.textures.GpuTextureView;
//#endif
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.resources.ResourceLocation;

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

//#if MC >= 26.3
    //$$ ChaosGpuBuffer foreignBuffer(GpuBuffer buffer);
//$$
    //$$ ChaosGpuTexture foreignTexture(GpuTextureView view);
//$$
    //$$ ChaosGpuTexture foreignTexture(GpuTextureView view, GpuSampler sampler);
//$$
    //$$ ChaosGpuTexture createHostTexture2D(String label, ChaosGpuTextureFormat format, int width, int height);
//$$
    //$$ GpuTextureView hostView(ChaosGpuTexture texture);
//$$
    //$$ GpuBuffer hostView(ChaosGpuBuffer buffer);
//$$
//#endif

    ChaosGpuHostGlobals hostGlobals();

    ChaosGpuDepthTarget currentDepthTarget();

    ChaosGpuVertexInput createVertexInput(ChaosGpuVertexInputDescriptor descriptor);

    ChaosGpuPipeline createPipeline(ChaosGpuPipelineDescriptor descriptor);

    ChaosGpuPendingPipeline beginPipeline(ChaosGpuPipelineDescriptor descriptor);

    ChaosGpuRenderPass beginRenderPass(String label);

    ChaosGpuComputePass beginComputePass(String label);

    void bindHost(ChaosGpuBindings bindings);

    ChaosGpuTimer createTimer(String label, int scopes, int markersPerFrame);

    void countCommands(ChaosGpuCommandCounter counter);

    void barrier(int barriers);

    void finish();

    void captureHostState(ChaosGpuHostState state, int parts);

    void restoreHostState(ChaosGpuHostState state);

    void releaseVertexInput();

    void endFrame();

    void forgetHostBindings();

    void flushDeletions();

    void checkErrors(String stage);

    boolean failIfErrored(String stage);
}

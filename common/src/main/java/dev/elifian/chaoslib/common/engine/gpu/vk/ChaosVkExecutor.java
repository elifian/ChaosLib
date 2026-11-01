//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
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
import dev.elifian.chaoslib.common.engine.gpu.vk.host.ChaosVkHostPass;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.util.vma.VmaBudget;
import org.lwjgl.vulkan.KHRDynamicRendering;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCopy;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkBufferImageCopy;
import org.lwjgl.vulkan.VkClearColorValue;
import org.lwjgl.vulkan.VkClearDepthStencilValue;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkImageBlit;
import org.lwjgl.vulkan.VkImageCopy;
import org.lwjgl.vulkan.VkImageSubresourceRange;
import org.lwjgl.vulkan.VkMemoryHeap;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.lwjgl.vulkan.VkSamplerCreateInfo;

@ClientOnly
public final class ChaosVkExecutor implements ChaosGpuExecutor {
    private static final String UNAVAILABLE = "none";
    private static final ChaosGpuSampler NEAREST_MIPMAP_CLAMP = ChaosGpuSampler.NEAREST_CLAMP.withMipmap(true);
    private static final long UNKNOWN_MEMORY = -1L;
    static final int KIND_BUFFER = 0;
    static final int KIND_1D = 1;
    static final int KIND_2D = 2;
    static final int KIND_3D = 3;
    static final int KINDS = 4;
    private static final int HOST_SUSPENDED = 0;
    private static final int MAX_UNITS = 128;
    private static final int MAX_BUFFER_SLOTS = 64;
    private static final int STAGING_ALIGNMENT = 16;
    private static final int FALLBACK_BUFFER_BYTES = 256;
    private static final long READBACK_MIN_BYTES = 1L << 16;

    final ChaosVkTexture[] textures = new ChaosVkTexture[MAX_UNITS * KINDS];
    final ChaosVkTexture[] images = new ChaosVkTexture[MAX_UNITS];
    final int[] imageLevels = new int[MAX_UNITS];
    final ChaosVkBuffer[] uniformBuffers = new ChaosVkBuffer[MAX_BUFFER_SLOTS];
    final long[] uniformOffsets = new long[MAX_BUFFER_SLOTS];
    final long[] uniformSizes = new long[MAX_BUFFER_SLOTS];
    final ChaosVkBuffer[] storageBuffers = new ChaosVkBuffer[MAX_BUFFER_SLOTS];
    ChaosVkDevice device;
    ChaosGpuCommandCounter commandCounter;
    int bindingEpoch;

    private final ChaosVkPass pass = new ChaosVkPass(this);
    private final ChaosVkHostPass.Resumer hostResumer = new ChaosVkHostPass.Resumer() {
        @Override
        public void resume() {
            ChaosVkExecutor.this.pass.release();
            VkCommandBuffer commands = device().currentCommands();
            flushBarriers(commands);
            ChaosVkHostPass.resume(commands);
        }

        @Override
        public boolean handOverRendering() {
            return ChaosVkExecutor.this.pass.handOverRendering();
        }
    };
    private final ChaosVkHostGlobals hostGlobals = new ChaosVkHostGlobals(this);
    private final Map<GpuTextureView, ChaosVkTexture> foreignTextures = new HashMap<>();
    private final Map<GpuBuffer, ChaosVkBuffer> foreignBuffers = new WeakHashMap<>();
    private final long[] samplers = new long[ChaosGpuSampler.STATE_COUNT * 2];
    private final ChaosVkTexture[] fallbackTextures = new ChaosVkTexture[ChaosVkSpirv.ScalarType.values().length * KINDS];
    private final ChaosVkTexture[] fallbackTexelBuffers = new ChaosVkTexture[ChaosVkSpirv.ScalarType.values().length];
    private ChaosVkBuffer fallbackBuffer;
    private ChaosVkRenderTarget mainTarget;
    private boolean written;
    private long pendingSrcStages;
    private long pendingSrcAccess;
    private long pendingDstStages;
    private long pendingDstAccess;
    private long foreignStages;
    private long foreignAccess;
    private long foreignWriteAccess;
    private boolean foreignWritten;
    private long readbackBuffer;
    private long readbackAllocation;
    private long readbackMapped;
    private long readbackSize;

    public ChaosVkExecutor() {
        this.device = ChaosVkDevice.current();
    }

    ChaosVkDevice device() {
        if (this.device == null) {
            this.device = ChaosVkDevice.current();
            if (this.device == null) throw new IllegalStateException("ChaosGpu Vulkan executor needs a Vulkan device");
        }
        return this.device;
    }

    @Override
    public boolean isAvailable() {
        if (this.device == null) this.device = ChaosVkDevice.current();
        return this.device != null;
    }

    private static <T extends ChaosVkResource> T cast(Object resource, Class<T> type) {
        if (!type.isInstance(resource)) throw new IllegalArgumentException("Not a Vulkan resource: " + resource);
        T vkResource = type.cast(resource);
        if (vkResource.isClosed()) throw new IllegalStateException("ChaosGpu resource used after close: " + vkResource);
        return vkResource;
    }

    static ChaosVkBuffer vk(ChaosGpuBuffer buffer) {
        return cast(buffer, ChaosVkBuffer.class);
    }

    static ChaosVkTexture vk(ChaosGpuTexture texture) {
        return cast(texture, ChaosVkTexture.class);
    }

    static ChaosVkRenderTarget vk(ChaosGpuRenderTarget target) {
        return cast(target, ChaosVkRenderTarget.class);
    }

    static ChaosVkVertexInput vk(ChaosGpuVertexInput input) {
        return cast(input, ChaosVkVertexInput.class);
    }

    static ChaosVkPipeline vk(ChaosGpuPipeline pipeline) {
        return cast(pipeline, ChaosVkPipeline.class);
    }

    static long handle(GpuBufferSlice slice) {
        return ((VulkanGpuBuffer) slice.buffer()).vkBuffer();
    }

    private TransientMemory transientMemory() {
        return device().encoder.transientMemory();
    }

    GpuBufferSlice uploadVertex(ByteBuffer data) {
        return transientMemory().uploadGpu(data, STAGING_ALIGNMENT, GpuBuffer.USAGE_VERTEX);
    }

    GpuBufferSlice uploadIndirect(long commands, long bytes) {
        try (GpuBufferSlice.MappedView mapped = transientMemory().allocateGpuMapped(bytes, STAGING_ALIGNMENT, GpuBuffer.USAGE_INDIRECT_PARAMETERS)) {
            MemoryUtil.memCopy(commands, MemoryUtil.memAddress(mapped.data()), bytes);
            return mapped.slice();
        }
    }

    GpuBufferSlice uploadBlocks(List<ByteBuffer> blocks) {
        return transientMemory().uploadGpu(blocks, device().uniformAlignment, GpuBuffer.USAGE_UNIFORM);
    }

    private VkCommandBuffer record() {
        this.pass.endRendering();
        markHostRecording();
        return device().commands();
    }

    private VkCommandBuffer transfer(ChaosVkResource source, ChaosVkResource target) {
        VkCommandBuffer commands = record();
        if (source != null) source.use(ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_READ, false);
        target.use(ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_WRITE, true);
        flushBarriers(commands);
        return commands;
    }

    void requireBarrier(long srcStages, long srcAccess, long dstStages, long dstAccess) {
        this.pendingSrcStages |= srcStages;
        this.pendingSrcAccess |= srcAccess;
        this.pendingDstStages |= dstStages;
        this.pendingDstAccess |= dstAccess;
    }

    boolean hasPendingBarrier() {
        return this.pendingDstStages != 0L;
    }

    void flushBarriers(VkCommandBuffer commands) {
        if (this.pendingDstStages == 0L) return;
        ChaosVkDevice.barrier(commands, this.pendingSrcStages, this.pendingSrcAccess, this.pendingDstStages, this.pendingDstAccess);
        this.pendingSrcStages = 0L;
        this.pendingSrcAccess = 0L;
        this.pendingDstStages = 0L;
        this.pendingDstAccess = 0L;
    }

    void markWritten() {
        this.written = true;
    }

    void useForeign(long stages, long access, boolean write) {
        if (write) {
            this.foreignWritten = true;
            boolean attachment = (access & ChaosVkDevice.ATTACHMENT_WRITES) != 0L;
            if (!attachment || (this.foreignWriteAccess & access) != access) {
                requireBarrier(ChaosVkDevice.STAGE_ALL_COMMANDS, ChaosVkDevice.ACCESS_MEMORY_READ_WRITE, stages, access);
                this.foreignWriteAccess = attachment ? this.foreignWriteAccess | access : 0L;
            }
            this.foreignStages = 0L;
            this.foreignAccess = 0L;
            return;
        }
        this.foreignWriteAccess = 0L;
        if ((this.foreignStages & stages) != stages || (this.foreignAccess & access) != access) {
            this.foreignStages |= stages;
            this.foreignAccess |= access;
            requireBarrier(ChaosVkDevice.STAGE_ALL_COMMANDS, ChaosVkDevice.ACCESS_MEMORY_READ_WRITE, this.foreignStages, this.foreignAccess);
        }
    }

    void markHostRecording() {
        this.foreignStages = 0L;
        this.foreignAccess = 0L;
        this.foreignWriteAccess = 0L;
    }

    void releaseForeign(VkCommandBuffer commands) {
        if (this.foreignWritten) {
            this.foreignWritten = false;
            ChaosVkDevice.memoryBarrier(commands);
        }
    }

    void releaseHost(VkCommandBuffer commands) {
        this.foreignWritten = false;
        ChaosVkDevice.memoryBarrier(commands);
    }

    @Override
    public String name() {
        return "vulkan";
    }

    @Override
    public boolean supports(ChaosGpuFeature feature) {
        if (!isAvailable()) return false;
        ChaosVkDevice vkDevice = device();
        return switch (feature) {
            case TEXTURE_BUFFER, INSTANCED_DRAW, INSTANCED_ARRAYS, GLSL_150, GLSL_330, GLSL_430, UNIFORM_BUFFER, SHADER_STORAGE, COMPUTE, MEMORY_BARRIER, MULTI_DRAW_INDIRECT, FLOAT_RENDER_TARGET -> true;
            case SHADER_IMAGE -> vkDevice.has(ChaosVkDevice.UNFORMATTED_IMAGES) && vkDevice.has(ChaosVkDevice.SHADER_STORES);
            case PER_ATTACHMENT_BLEND -> vkDevice.has(ChaosVkDevice.INDEPENDENT_BLEND);
            case TESSELLATION -> vkDevice.has(ChaosVkDevice.TESSELLATION);
            case TIMER_QUERY -> vkDevice.timestampBits > 0;
            case TRANSFORM_FEEDBACK -> false;
        };
    }

    @Override
    public String vendor() {
        return isAvailable() ? device().vendorName : UNAVAILABLE;
    }

    @Override
    public String renderer() {
        return isAvailable() ? device().deviceName : UNAVAILABLE;
    }

    @Override
    public String version() {
        return isAvailable() ? device().driverInfo : UNAVAILABLE;
    }

    @Override
    public long videoMemoryTotalBytes() {
        return deviceLocalMemory(true);
    }

    @Override
    public long videoMemoryFreeBytes() {
        return deviceLocalMemory(false);
    }

    private long deviceLocalMemory(boolean isTotal) {
        if (!isAvailable()) return UNKNOWN_MEMORY;
        ChaosVkDevice device = device();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPhysicalDeviceMemoryProperties memory = VkPhysicalDeviceMemoryProperties.malloc(stack);
            VK10.vkGetPhysicalDeviceMemoryProperties(device.vk.getPhysicalDevice(), memory);
            VmaBudget.Buffer budgets = VmaBudget.malloc(VK10.VK_MAX_MEMORY_HEAPS, stack);
            Vma.vmaGetHeapBudgets(device.vma, budgets);
            long bytes = 0L;
            for (int heapIndex = 0; heapIndex < memory.memoryHeapCount(); heapIndex++) {
                VkMemoryHeap heap = memory.memoryHeaps(heapIndex);
                if ((heap.flags() & VK10.VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) != 0) {
                    bytes += isTotal ? heap.size() : Math.max(0L, heap.size() - budgets.get(heapIndex).usage());
                }
            }
            return bytes;
        }
    }

    @Override
    public int maxVertexTextureUnits() {
        return Math.min(device().maxSamplersPerStage, MAX_UNITS);
    }

    @Override
    public int maxTextureSize() {
        return device().maxImageDimension2D;
    }

    @Override
    public boolean isColorRenderable(ChaosGpuTextureFormat format) {
        return !format.isDepth() && device().supportsOptimal(ChaosVkDevice.format(format), VK10.VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT);
    }

    @Override
    public ChaosGpuBuffer createBuffer(String label, long bytes, ChaosGpuBufferUsage usage) {
        device();
        return new ChaosVkBuffer(this, label, bytes, usage);
    }

    @Override
    public ChaosGpuBuffer createBuffer(String label, ByteBuffer data, ChaosGpuBufferUsage usage) {
        device();
        ChaosVkBuffer buffer = new ChaosVkBuffer(this, label, data.remaining(), usage);
        writeBuffer(buffer, 0L, data);
        return buffer;
    }

    @Override
    public boolean resizeBuffer(ChaosGpuBuffer target, long bytes, long preservedBytes) {
        ChaosVkBuffer buffer = vk(target);
        ChaosVkDevice vkDevice = device();
        long oldHandle = buffer.handle;
        long oldAllocation = buffer.allocation;
        long oldSize = buffer.size;
        buffer.use(ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_READ, false);
        if (buffer.allocate(bytes) != VK10.VK_SUCCESS) return false;
        long preserved = Math.min(Math.min(preservedBytes, bytes), oldSize);
        buffer.resetSync();
        if (preserved > 0L) {
            VkCommandBuffer commands = transfer(null, buffer);
            copy(commands, oldHandle, 0L, buffer.handle, 0L, preserved);
        }
        for (ChaosVkTexture view : buffer.views) view.rebuildBufferView();
        long vma = vkDevice.vma;
        vkDevice.destroyLater(() -> Vma.vmaDestroyBuffer(vma, oldHandle, oldAllocation));
        this.bindingEpoch++;
        return true;
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer target, long byteOffset, ByteBuffer data) {
        ChaosVkBuffer buffer = vk(target);
        int bytes = data.remaining();
        if (bytes == 0) return;
        VkCommandBuffer commands = transfer(null, buffer);
        GpuBufferSlice slice = transientMemory().uploadStaging(data, STAGING_ALIGNMENT, GpuBuffer.USAGE_COPY_SRC);
        copy(commands, handle(slice), slice.offset(), buffer.handle, byteOffset, bytes);
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer target, long byteOffset, IntBuffer data) {
        writeBuffer(target, byteOffset, MemoryUtil.memByteBuffer(MemoryUtil.memAddress(data), data.remaining() << 2));
    }

    @Override
    public void writeBuffer(ChaosGpuBuffer target, long byteOffset, FloatBuffer data) {
        writeBuffer(target, byteOffset, MemoryUtil.memByteBuffer(MemoryUtil.memAddress(data), data.remaining() << 2));
    }

    @Override
    public void readBuffer(ChaosGpuBuffer source, long byteOffset, ByteBuffer destination) {
        readback(vk(source), byteOffset, MemoryUtil.memAddress(destination), destination.remaining());
    }

    @Override
    public void readBuffer(ChaosGpuBuffer source, long byteOffset, IntBuffer destination) {
        readback(vk(source), byteOffset, MemoryUtil.memAddress(destination), (long) destination.remaining() << 2);
    }

    @Override
    public void readBuffer(ChaosGpuBuffer source, long byteOffset, FloatBuffer destination) {
        readback(vk(source), byteOffset, MemoryUtil.memAddress(destination), (long) destination.remaining() << 2);
    }

    private void readback(ChaosVkBuffer source, long byteOffset, long destination, long bytes) {
        if (bytes == 0L) return;
        ChaosVkDevice vkDevice = device();
        ensureReadback(vkDevice, bytes);
        VkCommandBuffer commands = record();
        source.use(ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_READ, false);
        flushBarriers(commands);
        copy(commands, source.handle, byteOffset, this.readbackBuffer, 0L, bytes);
        ChaosVkDevice.barrier(commands, ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_WRITE, ChaosVkDevice.STAGE_HOST, ChaosVkDevice.ACCESS_HOST_READ);
        vkDevice.submitAndWait();
        Vma.vmaInvalidateAllocation(vkDevice.vma, this.readbackAllocation, 0L, bytes);
        MemoryUtil.memCopy(this.readbackMapped, destination, bytes);
    }

    private void ensureReadback(ChaosVkDevice vkDevice, long bytes) {
        if (this.readbackSize >= bytes) return;
        long size = Math.max(READBACK_MIN_BYTES, Long.highestOneBit(bytes - 1L) << 1);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(size)
                    .usage(VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE);
            VmaAllocationCreateInfo allocationInfo = VmaAllocationCreateInfo.calloc(stack).usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_HOST).flags(Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_RANDOM_BIT | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT);
            LongBuffer buffer = stack.mallocLong(1);
            PointerBuffer memory = stack.mallocPointer(1);
            VmaAllocationInfo mapped = VmaAllocationInfo.calloc(stack);
            vkDevice.check(Vma.vmaCreateBuffer(vkDevice.vma, bufferInfo, allocationInfo, buffer, memory, mapped), "create a readback buffer");
            if (this.readbackBuffer != 0L) {
                Vma.vmaDestroyBuffer(vkDevice.vma, this.readbackBuffer, this.readbackAllocation);
            }
            this.readbackBuffer = buffer.get(0);
            this.readbackAllocation = memory.get(0);
            this.readbackMapped = mapped.pMappedData();
            this.readbackSize = size;
        }
    }

    @Override
    public void copyBuffer(ChaosGpuBuffer source, ChaosGpuBuffer target, long sourceOffset, long targetOffset, long bytes) {
        ChaosVkBuffer from = vk(source);
        ChaosVkBuffer to = vk(target);
        copy(transfer(from, to), from.handle, sourceOffset, to.handle, targetOffset, bytes);
    }

    @Override
    public void clearBuffer(ChaosGpuBuffer target) {
        ChaosVkBuffer buffer = vk(target);
        VK10.vkCmdFillBuffer(transfer(null, buffer), buffer.handle, 0L, VK10.VK_WHOLE_SIZE, 0);
    }

    private static void copy(VkCommandBuffer commands, long source, long sourceOffset, long target, long targetOffset, long bytes) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCopy.Buffer region = VkBufferCopy.calloc(1, stack).srcOffset(sourceOffset).dstOffset(targetOffset).size(bytes);
            VK10.vkCmdCopyBuffer(commands, source, target, region);
        }
    }

    @Override
    public ChaosGpuTexture createTextureBuffer(String label, ChaosGpuBuffer buffer, ChaosGpuTextureBufferFormat format) {
        device();
        ChaosVkTexture texture = ChaosVkTexture.buffer(this, label);
        texture.attach(buffer == null ? null : vk(buffer), format);
        return texture;
    }

    @Override
    public void retargetTextureBuffer(ChaosGpuTexture texture, ChaosGpuBuffer buffer, ChaosGpuTextureBufferFormat format) {
        vk(texture).attach(buffer == null ? null : vk(buffer), format);
    }

    private ChaosVkTexture createImage(String label, int type, ChaosGpuTextureFormat format, int width, int height, int depth, int levels) {
        device();
        ChaosVkTexture texture = ChaosVkTexture.image(this, label, type, format, width, height, depth, levels);
        texture.sampler = samplerHandle(ChaosGpuSampler.NEAREST_CLAMP, false);
        return texture;
    }

    @Override
    public ChaosGpuTexture createTexture1D(String label, ChaosGpuTextureFormat format, int width) {
        return createImage(label, ChaosVkTexture.TYPE_1D, format, width, 1, 1, 1);
    }

    @Override
    public ChaosGpuTexture createTexture2D(String label, ChaosGpuTextureFormat format, int width, int height, int levels) {
        return createImage(label, ChaosVkTexture.TYPE_2D, format, width, height, 1, levels);
    }

    @Override
    public ChaosGpuTexture createTexture3D(String label, ChaosGpuTextureFormat format, int width, int height, int depth) {
        return createImage(label, ChaosVkTexture.TYPE_3D, format, width, height, depth, 1);
    }

    @Override
    public void writeTexture1D(ChaosGpuTexture texture, int x, int width, ChaosGpuTextureFormat format, ByteBuffer data) {
        writeTexture(vk(texture), x, 0, 0, width, 1, 1, format, data);
    }

    @Override
    public void writeTexture2D(ChaosGpuTexture texture, int x, int y, int width, int height, ChaosGpuTextureFormat format, ByteBuffer data) {
        writeTexture(vk(texture), x, y, 0, width, height, 1, format, data);
    }

    @Override
    public void writeTexture3D(ChaosGpuTexture texture, int x, int y, int z, int width, int height, int depth, ChaosGpuTextureFormat format, ByteBuffer data) {
        writeTexture(vk(texture), x, y, z, width, height, depth, format, data);
    }

    private void writeTexture(ChaosVkTexture texture, int x, int y, int z, int width, int height, int depth, ChaosGpuTextureFormat format, ByteBuffer data) {
        int component = ChaosVkDevice.componentBytes(format);
        VkCommandBuffer commands = transfer(null, texture);
        TransientMemory memory = transientMemory();
        GpuBufferSlice slice;
        if (format.channels() == 3 && component != 0) {
            ByteBuffer expanded = expandRgb(format, component, width * height * depth, data);
            try {
                slice = memory.uploadStaging(expanded, STAGING_ALIGNMENT, GpuBuffer.USAGE_COPY_SRC);
            } finally {
                MemoryUtil.memFree(expanded);
            }
        } else {
            slice = memory.uploadStaging(data, STAGING_ALIGNMENT, GpuBuffer.USAGE_COPY_SRC);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferImageCopy.Buffer region = VkBufferImageCopy.calloc(1, stack).bufferOffset(slice.offset()).bufferRowLength(width).bufferImageHeight(height);
            region.imageSubresource().set(texture.aspect, 0, 0, 1);
            region.imageOffset().set(x, y, z);
            region.imageExtent().set(width, height, depth);
            VK10.vkCmdCopyBufferToImage(commands, handle(slice), texture.image, VK10.VK_IMAGE_LAYOUT_GENERAL, region);
        }
        releaseForeign(commands);
    }

    private static ByteBuffer expandRgb(ChaosGpuTextureFormat format, int component, int texels, ByteBuffer data) {
        ByteBuffer expanded = MemoryUtil.memAlloc(texels * component * 4);
        int rgbBytes = component * 3;
        int base = data.position();
        for (int texel = 0; texel < texels; texel++) {
            int sourceOffset = base + texel * rgbBytes;
            int targetOffset = texel * component * 4;
            for (int index = 0; index < rgbBytes; index++) {
                expanded.put(targetOffset + index, data.get(sourceOffset + index));
            }
            switch (component) {
                case 1 -> expanded.put(targetOffset + 3, (byte) 0xFF);
                case 2 -> expanded.putShort(targetOffset + 6, format == ChaosGpuTextureFormat.RGB16F ? (short) 0x3C00 : (short) 0xFFFF);
                default -> expanded.putFloat(targetOffset + 12, 1.0f);
            }
        }
        return expanded;
    }

    @Override
    public void setSampler(ChaosGpuTexture target, ChaosGpuSampler sampler) {
        ChaosVkTexture texture = vk(target);
        if (texture.owned) {
            if (sampler.equals(texture.appliedSampler)) return;
            texture.appliedSampler = sampler;
        }
        texture.samplerState = sampler;
        texture.samplerReversed = !texture.owned && texture.isDepth();
        texture.sampler = samplerHandle(sampler, texture.samplerReversed);
    }

    long compareSampler(ChaosVkTexture texture, boolean compares) {
        ChaosGpuSampler state = texture.samplerState;
        if (state.compareLessEqual() == compares) return texture.sampler;
        return samplerHandle(state.withCompare(compares), texture.samplerReversed);
    }

    private long samplerHandle(ChaosGpuSampler sampler, boolean reversedDepth) {
        int slot = reversedDepth ? sampler.index() + ChaosGpuSampler.STATE_COUNT : sampler.index();
        long cached = this.samplers[slot];
        if (cached != 0L) return cached;
        ChaosVkDevice vkDevice = device();
        int wrap = sampler.wrap() == ChaosGpuSampler.Wrap.REPEAT ? VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT : VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
        int compare = reversedDepth ? VK10.VK_COMPARE_OP_GREATER_OR_EQUAL : VK10.VK_COMPARE_OP_LESS_OR_EQUAL;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSamplerCreateInfo samplerInfo = VkSamplerCreateInfo.calloc(stack)
                    .sType$Default()
                    .magFilter(filter(sampler.magFilter()))
                    .minFilter(filter(sampler.minFilter()))
                    .mipmapMode(sampler.minFilter() == ChaosGpuSampler.Filter.LINEAR ? VK10.VK_SAMPLER_MIPMAP_MODE_LINEAR : VK10.VK_SAMPLER_MIPMAP_MODE_NEAREST)
                    .addressModeU(wrap)
                    .addressModeV(wrap)
                    .addressModeW(wrap)
                    .compareEnable(sampler.compareLessEqual())
                    .compareOp(compare)
                    .minLod(0.0f)
                    .maxLod(sampler.mipmap() ? VK10.VK_LOD_CLAMP_NONE : 0.0f)
                    .borderColor(VK10.VK_BORDER_COLOR_FLOAT_TRANSPARENT_BLACK);
            LongBuffer vkSampler = stack.mallocLong(1);
            vkDevice.check(VK10.vkCreateSampler(vkDevice.vk, samplerInfo, null, vkSampler), "create a sampler");
            this.samplers[slot] = vkSampler.get(0);
            return vkSampler.get(0);
        }
    }

    private static int filter(ChaosGpuSampler.Filter filter) {
        return filter == ChaosGpuSampler.Filter.LINEAR ? VK10.VK_FILTER_LINEAR : VK10.VK_FILTER_NEAREST;
    }

    @Override
    public void generateMipmaps(ChaosGpuTexture target) {
        ChaosVkTexture texture = vk(target);
        if (texture.levels < 2) return;
        VkCommandBuffer commands = record();
        texture.use(ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_READ | ChaosVkDevice.ACCESS_TRANSFER_WRITE, true);
        flushBarriers(commands);
        int filter = !texture.isDepth() && !texture.format.isInteger() ? VK10.VK_FILTER_LINEAR : VK10.VK_FILTER_NEAREST;
        int width = texture.width;
        int height = texture.height;
        int depth = texture.depth;
        for (int level = 1; level < texture.levels; level++) {
            int nextWidth = Math.max(width >> 1, 1);
            int nextHeight = Math.max(height >> 1, 1);
            int nextDepth = Math.max(depth >> 1, 1);
            blit(commands, texture.image, texture.image, texture.aspect, level - 1, width, height, depth, level, nextWidth, nextHeight, nextDepth, filter);
            if (level + 1 < texture.levels) ChaosVkDevice.mipBarrier(commands, texture.image, texture.aspect, level);
            width = nextWidth;
            height = nextHeight;
            depth = nextDepth;
        }
    }

    private static void blit(VkCommandBuffer commands, long sourceImage, long targetImage, int aspect, int sourceLevel, int sourceWidth, int sourceHeight, int sourceDepth, int targetLevel, int targetWidth, int targetHeight, int targetDepth, int filter) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageBlit.Buffer region = VkImageBlit.calloc(1, stack);
            region.srcSubresource().set(aspect, sourceLevel, 0, 1);
            region.srcOffsets(1).set(sourceWidth, sourceHeight, sourceDepth);
            region.dstSubresource().set(aspect, targetLevel, 0, 1);
            region.dstOffsets(1).set(targetWidth, targetHeight, targetDepth);
            VK10.vkCmdBlitImage(commands, sourceImage, VK10.VK_IMAGE_LAYOUT_GENERAL, targetImage, VK10.VK_IMAGE_LAYOUT_GENERAL, region, filter);
        }
    }

    @Override
    public ChaosGpuRenderTarget createRenderTarget(String label, ChaosGpuTexture[] colorAttachments, ChaosGpuTexture depthAttachment) {
        device();
        ChaosVkTexture[] colors = new ChaosVkTexture[colorAttachments.length];
        for (int index = 0; index < colors.length; index++) colors[index] = vk(colorAttachments[index]);
        return new ChaosVkRenderTarget(this, label, colors, depthAttachment == null ? null : vk(depthAttachment));
    }

    @Override
    public ChaosGpuRenderTarget mainRenderTarget() {
        RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        ChaosVkTexture color = foreignTexture(main.getColorTextureView(), ChaosGpuSampler.NEAREST_CLAMP);
        GpuTextureView depthView = main.getDepthTextureView();
        ChaosVkTexture depth = depthView == null ? null : foreignTexture(depthView, ChaosGpuSampler.NEAREST_CLAMP);
        ChaosVkRenderTarget target = this.mainTarget;
        if (target == null || target.colors[0] != color || target.depth != depth) {
            target = new ChaosVkRenderTarget(this, "main", new ChaosVkTexture[] {color}, depth);
            this.mainTarget = target;
        }
        return target;
    }

    @Override
    public void clearRenderTarget(ChaosGpuRenderTarget target, int attachment, float r, float g, float b, float a) {
        ChaosVkTexture texture = vk(target).colors[attachment];
        VkCommandBuffer commands = transfer(null, texture);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearColorValue color = VkClearColorValue.calloc(stack).float32(stack.floats(r, g, b, texture.opaqueAlpha ? 1.0F : a));
            VkImageSubresourceRange.Buffer range = range(stack, VK10.VK_IMAGE_ASPECT_COLOR_BIT, texture.levels);
            VK10.vkCmdClearColorImage(commands, texture.image, VK10.VK_IMAGE_LAYOUT_GENERAL, color, range);
        }
        releaseForeign(commands);
    }

    @Override
    public void clearColorAttachments(ChaosGpuRenderTarget target, float[] rgba) {
        ChaosVkRenderTarget vkTarget = vk(target);
        ChaosVkTexture[] colors = vkTarget.colors;
        int rendered = 0;
        for (int attachment = 0; attachment < colors.length; attachment++) {
            ChaosVkTexture texture = colors[attachment];
            if (rendersClear(texture, vkTarget)) {
                rendered++;
            } else {
                int base = attachment * 4;
                clearRenderTarget(target, attachment, rgba[base], rgba[base + 1], rgba[base + 2], rgba[base + 3]);
            }
        }
        if (rendered == 0) return;
        VkCommandBuffer commands = record();
        for (ChaosVkTexture texture : colors) {
            if (rendersClear(texture, vkTarget)) {
                texture.use(ChaosVkDevice.STAGE_COLOR_OUTPUT, ChaosVkDevice.ACCESS_COLOR_WRITE, true);
            }
        }
        flushBarriers(commands);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkRenderingAttachmentInfo.Buffer attachments = VkRenderingAttachmentInfo.calloc(rendered, stack);
            int index = 0;
            for (int attachment = 0; attachment < colors.length; attachment++) {
                ChaosVkTexture texture = colors[attachment];
                if (rendersClear(texture, vkTarget)) {
                    int base = attachment * 4;
                    VkRenderingAttachmentInfo info = attachments.get(index++)
                            .sType$Default()
                            .imageView(texture.levelView(0))
                            .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                            .loadOp(VK10.VK_ATTACHMENT_LOAD_OP_CLEAR)
                            .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
                    info.clearValue().color()
                            .float32(0, rgba[base])
                            .float32(1, rgba[base + 1])
                            .float32(2, rgba[base + 2])
                            .float32(3, texture.opaqueAlpha ? 1.0F : rgba[base + 3]);
                }
            }
            VkRenderingInfo renderingInfo = VkRenderingInfo.calloc(stack)
                    .sType$Default()
                    .layerCount(1)
                    .viewMask(0)
                    .pColorAttachments(attachments);
            renderingInfo.renderArea().extent().set(vkTarget.width, vkTarget.height);
            KHRDynamicRendering.vkCmdBeginRenderingKHR(commands, renderingInfo);
            KHRDynamicRendering.vkCmdEndRenderingKHR(commands);
        }
        releaseForeign(commands);
    }

    private static boolean rendersClear(ChaosVkTexture texture, ChaosVkRenderTarget target) {
        return texture.attachable && texture.levels == 1 && texture.width == target.width && texture.height == target.height;
    }

    @Override
    public void clearDepth(ChaosGpuRenderTarget target, float depth) {
        ChaosVkTexture texture = vk(target).depth;
        if (texture == null) return;
        VkCommandBuffer commands = transfer(null, texture);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearDepthStencilValue value = VkClearDepthStencilValue.calloc(stack).depth(texture.owned ? depth : 1.0f - depth).stencil(0);
            VK10.vkCmdClearDepthStencilImage(commands, texture.image, VK10.VK_IMAGE_LAYOUT_GENERAL, value, range(stack, texture.aspect, texture.levels));
        }
        releaseForeign(commands);
    }

    private static VkImageSubresourceRange.Buffer range(MemoryStack stack, int aspect, int levels) {
        return VkImageSubresourceRange.calloc(1, stack)
                .aspectMask(aspect)
                .baseMipLevel(0)
                .levelCount(levels)
                .baseArrayLayer(0)
                .layerCount(1);
    }

    @Override
    public void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target) {
        ChaosVkTexture from = vk(source);
        ChaosVkTexture to = vk(target);
        VkCommandBuffer commands = transfer(from, to);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCopy.Buffer region = VkImageCopy.calloc(1, stack);
            region.srcSubresource().set(from.aspect, 0, 0, 1);
            region.dstSubresource().set(from.aspect, 0, 0, 1);
            region.extent().set(Math.min(from.width, to.width), Math.min(from.height, to.height), Math.min(from.depth, to.depth));
            VK10.vkCmdCopyImage(commands, from.image, VK10.VK_IMAGE_LAYOUT_GENERAL, to.image, VK10.VK_IMAGE_LAYOUT_GENERAL, region);
        }
        releaseForeign(commands);
    }

    @Override
    public void copyTexture(ChaosGpuTexture source, ChaosGpuTexture target, int x, int y, int width, int height) {
        ChaosVkTexture from = vk(source);
        ChaosVkTexture to = vk(target);
        int left = Math.max(x, 0);
        int bottom = Math.max(y, 0);
        int right = Math.min(x + width, Math.min(from.width, to.width));
        int top = Math.min(y + height, Math.min(from.height, to.height));
        if (right <= left || top <= bottom) return;
        VkCommandBuffer commands = transfer(from, to);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCopy.Buffer region = VkImageCopy.calloc(1, stack);
            region.srcSubresource().set(from.aspect, 0, 0, 1);
            region.dstSubresource().set(from.aspect, 0, 0, 1);
            region.srcOffset().set(left, bottom, 0);
            region.dstOffset().set(left, bottom, 0);
            region.extent().set(right - left, top - bottom, 1);
            VK10.vkCmdCopyImage(commands, from.image, VK10.VK_IMAGE_LAYOUT_GENERAL, to.image, VK10.VK_IMAGE_LAYOUT_GENERAL, region);
        }
        releaseForeign(commands);
    }

    @Override
    public void readTexture(ChaosGpuTexture texture, FloatBuffer destination) {
        ChaosVkTexture source = vk(texture);
        int texelBytes = texelBytes(source.vkFormat);
        long bytes = (long) source.width * source.height * texelBytes;
        ChaosVkDevice vkDevice = device();
        ensureReadback(vkDevice, bytes);
        VkCommandBuffer commands = record();
        source.use(ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_READ, false);
        flushBarriers(commands);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferImageCopy.Buffer region = VkBufferImageCopy.calloc(1, stack);
            int copyAspect = source.aspect == VK10.VK_IMAGE_ASPECT_COLOR_BIT ? source.aspect : VK10.VK_IMAGE_ASPECT_DEPTH_BIT;
            region.imageSubresource().set(copyAspect, 0, 0, 1);
            region.imageExtent().set(source.width, source.height, 1);
            VK10.vkCmdCopyImageToBuffer(commands, source.image, VK10.VK_IMAGE_LAYOUT_GENERAL, this.readbackBuffer, region);
        }
        ChaosVkDevice.barrier(commands, ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_WRITE, ChaosVkDevice.STAGE_HOST, ChaosVkDevice.ACCESS_HOST_READ);
        vkDevice.submitAndWait();
        Vma.vmaInvalidateAllocation(vkDevice.vma, this.readbackAllocation, 0L, bytes);
        ByteBuffer texels = MemoryUtil.memByteBuffer(this.readbackMapped, (int) bytes);
        int base = destination.position();
        for (int texel = 0; texel < source.width * source.height; texel++) {
            decodeTexel(source.vkFormat, texels, texel * texelBytes, destination, base + texel * 4);
        }
    }

    private static int texelBytes(int vkFormat) {
        return switch (vkFormat) {
            case VK10.VK_FORMAT_R8_UNORM, VK10.VK_FORMAT_R8_UINT, VK10.VK_FORMAT_R8_SINT -> 1;
            case VK10.VK_FORMAT_R16_UNORM, VK10.VK_FORMAT_R16_UINT, VK10.VK_FORMAT_R16_SFLOAT, VK10.VK_FORMAT_R8G8_UNORM -> 2;
            case VK10.VK_FORMAT_R16G16B16A16_UNORM, VK10.VK_FORMAT_R16G16B16A16_SFLOAT, VK10.VK_FORMAT_R16G16B16A16_UINT, VK10.VK_FORMAT_R32G32_SFLOAT -> 8;
            case VK10.VK_FORMAT_R32G32B32A32_SFLOAT, VK10.VK_FORMAT_R32G32B32A32_UINT, VK10.VK_FORMAT_R32G32B32A32_SINT -> 16;
            default -> 4;
        };
    }

    private static void decodeTexel(int vkFormat, ByteBuffer texels, int offset, FloatBuffer destination, int index) {
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
        float a = 1.0f;
        switch (vkFormat) {
            case VK10.VK_FORMAT_R8_UNORM -> r = unorm8(texels, offset);
            case VK10.VK_FORMAT_R8_UINT -> r = Byte.toUnsignedInt(texels.get(offset));
            case VK10.VK_FORMAT_R8_SINT -> r = texels.get(offset);
            case VK10.VK_FORMAT_R16_UNORM -> r = unorm16(texels, offset);
            case VK10.VK_FORMAT_R16_UINT -> r = Short.toUnsignedInt(texels.getShort(offset));
            case VK10.VK_FORMAT_R16_SFLOAT -> r = Float.float16ToFloat(texels.getShort(offset));
            case VK10.VK_FORMAT_R32_SFLOAT, VK10.VK_FORMAT_D32_SFLOAT -> r = texels.getFloat(offset);
            case VK10.VK_FORMAT_R32_UINT -> r = Integer.toUnsignedLong(texels.getInt(offset));
            case VK10.VK_FORMAT_R32_SINT -> r = texels.getInt(offset);
            case VK10.VK_FORMAT_X8_D24_UNORM_PACK32 -> r = (texels.getInt(offset) & 0xFFFFFF) / 16777215.0f;
            case VK10.VK_FORMAT_R8G8_UNORM -> {
                r = unorm8(texels, offset);
                g = unorm8(texels, offset + 1);
            }
            case VK10.VK_FORMAT_R16G16_UNORM -> {
                r = unorm16(texels, offset);
                g = unorm16(texels, offset + 2);
            }
            case VK10.VK_FORMAT_R16G16_SFLOAT -> {
                r = Float.float16ToFloat(texels.getShort(offset));
                g = Float.float16ToFloat(texels.getShort(offset + 2));
            }
            case VK10.VK_FORMAT_R32G32_SFLOAT -> {
                r = texels.getFloat(offset);
                g = texels.getFloat(offset + 4);
            }
            case VK10.VK_FORMAT_R8G8B8A8_UNORM, VK10.VK_FORMAT_R8G8B8A8_SRGB -> {
                r = unorm8(texels, offset);
                g = unorm8(texels, offset + 1);
                b = unorm8(texels, offset + 2);
                a = unorm8(texels, offset + 3);
            }
            case VK10.VK_FORMAT_B8G8R8A8_UNORM, VK10.VK_FORMAT_B8G8R8A8_SRGB -> {
                b = unorm8(texels, offset);
                g = unorm8(texels, offset + 1);
                r = unorm8(texels, offset + 2);
                a = unorm8(texels, offset + 3);
            }
            case VK10.VK_FORMAT_R8G8B8A8_SNORM -> {
                r = Math.max(texels.get(offset) / 127.0f, -1.0f);
                g = Math.max(texels.get(offset + 1) / 127.0f, -1.0f);
                b = Math.max(texels.get(offset + 2) / 127.0f, -1.0f);
                a = Math.max(texels.get(offset + 3) / 127.0f, -1.0f);
            }
            case VK10.VK_FORMAT_R8G8B8A8_UINT -> {
                r = Byte.toUnsignedInt(texels.get(offset));
                g = Byte.toUnsignedInt(texels.get(offset + 1));
                b = Byte.toUnsignedInt(texels.get(offset + 2));
                a = Byte.toUnsignedInt(texels.get(offset + 3));
            }
            case VK10.VK_FORMAT_R16G16B16A16_UNORM -> {
                r = unorm16(texels, offset);
                g = unorm16(texels, offset + 2);
                b = unorm16(texels, offset + 4);
                a = unorm16(texels, offset + 6);
            }
            case VK10.VK_FORMAT_R16G16B16A16_SFLOAT -> {
                r = Float.float16ToFloat(texels.getShort(offset));
                g = Float.float16ToFloat(texels.getShort(offset + 2));
                b = Float.float16ToFloat(texels.getShort(offset + 4));
                a = Float.float16ToFloat(texels.getShort(offset + 6));
            }
            case VK10.VK_FORMAT_R16G16B16A16_UINT -> {
                r = Short.toUnsignedInt(texels.getShort(offset));
                g = Short.toUnsignedInt(texels.getShort(offset + 2));
                b = Short.toUnsignedInt(texels.getShort(offset + 4));
                a = Short.toUnsignedInt(texels.getShort(offset + 6));
            }
            case VK10.VK_FORMAT_R32G32B32A32_SFLOAT -> {
                r = texels.getFloat(offset);
                g = texels.getFloat(offset + 4);
                b = texels.getFloat(offset + 8);
                a = texels.getFloat(offset + 12);
            }
            case VK10.VK_FORMAT_R32G32B32A32_UINT -> {
                r = Integer.toUnsignedLong(texels.getInt(offset));
                g = Integer.toUnsignedLong(texels.getInt(offset + 4));
                b = Integer.toUnsignedLong(texels.getInt(offset + 8));
                a = Integer.toUnsignedLong(texels.getInt(offset + 12));
            }
            case VK10.VK_FORMAT_R32G32B32A32_SINT -> {
                r = texels.getInt(offset);
                g = texels.getInt(offset + 4);
                b = texels.getInt(offset + 8);
                a = texels.getInt(offset + 12);
            }
            case VK10.VK_FORMAT_B10G11R11_UFLOAT_PACK32 -> {
                int packed = texels.getInt(offset);
                r = unsignedFloat(packed & 0x7FF, 6);
                g = unsignedFloat(packed >>> 11 & 0x7FF, 6);
                b = unsignedFloat(packed >>> 22 & 0x3FF, 5);
            }
            case VK10.VK_FORMAT_A2B10G10R10_UNORM_PACK32 -> {
                int packed = texels.getInt(offset);
                r = (packed & 0x3FF) / 1023.0f;
                g = (packed >>> 10 & 0x3FF) / 1023.0f;
                b = (packed >>> 20 & 0x3FF) / 1023.0f;
                a = (packed >>> 30) / 3.0f;
            }
            default -> throw new IllegalArgumentException("Cannot read back Vulkan format " + vkFormat);
        }
        destination.put(index, r)
                .put(index + 1, g)
                .put(index + 2, b)
                .put(index + 3, a);
    }

    private static float unorm8(ByteBuffer texels, int offset) {
        return Byte.toUnsignedInt(texels.get(offset)) / 255.0f;
    }

    private static float unorm16(ByteBuffer texels, int offset) {
        return Short.toUnsignedInt(texels.getShort(offset)) / 65535.0f;
    }

    private static float unsignedFloat(int bits, int mantissaBits) {
        int exponent = bits >>> mantissaBits;
        int mantissa = bits & (1 << mantissaBits) - 1;
        if (exponent == 0) return (float) (mantissa / (double) (1 << mantissaBits) * Math.pow(2.0, -14.0));
        if (exponent == 31) return mantissa == 0 ? Float.POSITIVE_INFINITY : Float.NaN;
        return (float) ((1.0 + mantissa / (double) (1 << mantissaBits)) * Math.pow(2.0, exponent - 15));
    }

    @Override
    public void copyDepth(ChaosGpuRenderTarget source, ChaosGpuRenderTarget target) {
        ChaosVkTexture from = vk(source).depth;
        ChaosVkTexture to = vk(target).depth;
        if (from == null || to == null) return;
        VkCommandBuffer commands = transfer(from, to);
        blit(commands, from.image, to.image, VK10.VK_IMAGE_ASPECT_DEPTH_BIT, 0, from.width, from.height, 1, 0, to.width, to.height, 1, VK10.VK_FILTER_NEAREST);
        releaseForeign(commands);
    }

    @Override
    public void blitColor(ChaosGpuRenderTarget source, int sourceAttachment, ChaosGpuRenderTarget target, int targetAttachment, boolean linear) {
        ChaosVkTexture from = vk(source).colors[sourceAttachment];
        ChaosVkRenderTarget renderTarget = vk(target);
        ChaosVkTexture to = renderTarget.colors[targetAttachment];
        VkCommandBuffer commands = transfer(from, to);
        blit(commands, from.image, to.image, VK10.VK_IMAGE_ASPECT_COLOR_BIT, 0, from.width, from.height, 1, 0, to.width, to.height, 1, linear ? VK10.VK_FILTER_LINEAR : VK10.VK_FILTER_NEAREST);
        releaseForeign(commands);
        renderTarget.resetDrawBuffers();
    }

    @Override
    public ChaosGpuTexture minecraftTexture(Identifier location) {
        GpuTextureView view = Minecraft.getInstance().getTextureManager().getTexture(location).getTextureView();
        return foreignTexture(view, view.mipLevels() > 1 ? NEAREST_MIPMAP_CLAMP : ChaosGpuSampler.NEAREST_CLAMP);
    }

    @Override
    public ChaosGpuBuffer foreignBuffer(GpuBuffer buffer) {
        device();
        ChaosVkBuffer wrapper = this.foreignBuffers.get(buffer);
        if (wrapper == null || wrapper.isClosed()) {
            wrapper = new ChaosVkBuffer(this, buffer);
            this.foreignBuffers.put(buffer, wrapper);
        } else {
            wrapper.refreshForeign();
        }
        return wrapper;
    }

    @Override
    public ChaosGpuTexture foreignTexture(GpuTextureView view) {
        return foreignTexture(view, ChaosGpuSampler.NEAREST_CLAMP);
    }

    @Override
    public ChaosGpuTexture foreignTexture(GpuTextureView view, GpuSampler sampler) {
        boolean mipmapped = sampler.getMaxLod().isEmpty() || sampler.getMaxLod().getAsDouble() > 0.0;
        ChaosGpuSampler.Wrap wrap = sampler.getAddressModeU() == AddressMode.REPEAT ? ChaosGpuSampler.Wrap.REPEAT : ChaosGpuSampler.Wrap.CLAMP_TO_EDGE;
        return foreignTexture(view, ChaosGpuSampler.of(samplerFilter(sampler.getMinFilter()), samplerFilter(sampler.getMagFilter()), wrap, mipmapped, false));
    }

    @Override
    public ChaosGpuTexture createHostTexture2D(String label, ChaosGpuTextureFormat format, int width, int height) {
        device();
        GpuDevice host = RenderSystem.getDevice();
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
        GpuTexture texture = host.createTexture(label, usage, hostFormat(format), width, height, 1, 1);
        ChaosVkTexture wrapper = foreignTexture(host.createTextureView(texture), ChaosGpuSampler.NEAREST_CLAMP);
        wrapper.hostTexture = texture;
        return wrapper;
    }

    @Override
    public GpuTextureView hostView(ChaosGpuTexture texture) {
        ChaosVkTexture wrapper = vk(texture);
        if (wrapper.foreign == null) {
            throw new IllegalArgumentException("Texture is not host-visible: " + wrapper.label());
        }
        return wrapper.foreign;
    }

    @Override
    public GpuBuffer hostView(ChaosGpuBuffer buffer) {
        ChaosVkBuffer wrapper = vk(buffer);
        long stages = ChaosVkDevice.STAGE_VERTEX | ChaosVkDevice.STAGE_FRAGMENT;
        wrapper.use(stages, ChaosVkDevice.ACCESS_SHADER_READ | ChaosVkDevice.ACCESS_UNIFORM_READ, false);
        if (hasPendingBarrier()) flushBarriers(record());
        return wrapper.hostView();
    }

    void forgetForeign(GpuTextureView view) {
        this.foreignTextures.remove(view);
    }

    private static ChaosGpuSampler.Filter samplerFilter(FilterMode mode) {
        return mode == FilterMode.LINEAR ? ChaosGpuSampler.Filter.LINEAR : ChaosGpuSampler.Filter.NEAREST;
    }

    private static GpuFormat hostFormat(ChaosGpuTextureFormat format) {
        int vkFormat = ChaosVkDevice.format(format);
        for (GpuFormat candidate : GpuFormat.values()) {
            if (VulkanConst.toVk(candidate) == vkFormat) return candidate;
        }
        throw new IllegalArgumentException("No host format for " + format);
    }

    ChaosVkTexture foreignTexture(GpuTextureView view, ChaosGpuSampler sampler) {
        device();
        ChaosVkTexture texture = this.foreignTextures.get(view);
        if (texture == null || texture.isClosed()) {
            texture = ChaosVkTexture.foreign(this, (VulkanGpuTextureView) view);
            this.foreignTextures.put(view, texture);
        } else {
            texture.refreshForeign();
        }
        texture.samplerState = sampler;
        texture.samplerReversed = texture.isDepth();
        texture.sampler = samplerHandle(sampler, texture.samplerReversed);
        return texture;
    }

    @Override
    public ChaosGpuTexture lightmapTexture() {
        return this.hostGlobals.shaderTexture(ChaosGpuLayout.UNIT_LIGHTMAP);
    }

    @Override
    public ChaosGpuHostGlobals hostGlobals() {
        return this.hostGlobals;
    }

    @Override
    public ChaosGpuDepthTarget currentDepthTarget() {
        RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuTextureView depthView = main.getDepthTextureView();
        if (depthView == null) return null;
        return new ChaosGpuDepthTarget(foreignTexture(depthView, ChaosGpuSampler.NEAREST_CLAMP), main.width, main.height, false, true);
    }

    @Override
    public ChaosGpuVertexInput createVertexInput(ChaosGpuVertexInputDescriptor descriptor) {
        device();
        return new ChaosVkVertexInput(this, descriptor);
    }

    @Override
    public ChaosGpuPipeline createPipeline(ChaosGpuPipelineDescriptor descriptor) {
        return beginPipeline(descriptor).finish();
    }

    @Override
    public ChaosGpuPendingPipeline beginPipeline(ChaosGpuPipelineDescriptor descriptor) {
        device();
        return ChaosVkPipeline.begin(this, descriptor);
    }

    @Override
    public ChaosGpuRenderPass beginRenderPass(String label) {
        return this.pass.begin(label);
    }

    @Override
    public ChaosGpuComputePass beginComputePass(String label) {
        return this.pass.begin(label);
    }

    @Override
    public void bindHost(ChaosGpuBindings bindings) {
        if (this.commandCounter != null) this.commandCounter.countResourceBinds(bindings.size());
        applyBindings(bindings);
    }

    void bindUniformBuffer(int slot, ChaosVkBuffer buffer, long offset, long size) {
        this.uniformBuffers[slot] = buffer;
        this.uniformOffsets[slot] = offset;
        this.uniformSizes[slot] = size;
    }

    void applyBindings(ChaosGpuBindings bindings) {
        for (int index = 0; index < bindings.size(); index++) {
            int slot = bindings.slot(index);
            ChaosGpuResource resource = bindings.resource(index);
            switch (bindings.kind(index)) {
                case STORAGE -> this.storageBuffers[slot] = buffer(resource);
                case UNIFORM -> bindUniformBuffer(slot, buffer(resource), 0L, 0L);
                case TEXTURE_BUFFER -> this.textures[slot * KINDS + KIND_BUFFER] = texture(resource);
                case TEXTURE_1D -> this.textures[slot * KINDS + KIND_1D] = texture(resource);
                case TEXTURE_2D -> this.textures[slot * KINDS + KIND_2D] = texture(resource);
                case TEXTURE_3D -> this.textures[slot * KINDS + KIND_3D] = texture(resource);
                case IMAGE -> {
                    this.images[slot] = texture(resource);
                    this.imageLevels[slot] = bindings.level(index);
                }
                case FEEDBACK -> throw new UnsupportedOperationException("Vulkan does not provide transform feedback");
            }
        }
        this.bindingEpoch++;
    }

    private static ChaosVkBuffer buffer(ChaosGpuResource resource) {
        return resource == null ? null : vk((ChaosGpuBuffer) resource);
    }

    private static ChaosVkTexture texture(ChaosGpuResource resource) {
        return resource == null ? null : vk((ChaosGpuTexture) resource);
    }

    ChaosVkBuffer fallbackBuffer() {
        if (this.fallbackBuffer == null) {
            ChaosVkDevice vkDevice = device();
            this.fallbackBuffer = new ChaosVkBuffer(this, "ChaosGpu fallback buffer", FALLBACK_BUFFER_BYTES, ChaosGpuBufferUsage.STATIC);
            VkCommandBuffer commands = vkDevice.initCommands();
            VK10.vkCmdFillBuffer(commands, this.fallbackBuffer.handle, 0L, VK10.VK_WHOLE_SIZE, 0);
            ChaosVkDevice.barrier(commands, ChaosVkDevice.STAGE_TRANSFER, ChaosVkDevice.ACCESS_TRANSFER_WRITE, ChaosVkDevice.STAGE_ALL_COMMANDS, ChaosVkDevice.ACCESS_MEMORY_READ_WRITE);
        }
        return this.fallbackBuffer;
    }

    ChaosVkTexture fallbackTexture(int kind, ChaosVkSpirv.ScalarType scalar) {
        int index = scalar.ordinal() * KINDS + kind;
        if (this.fallbackTextures[index] == null) {
            int type = kind == KIND_1D ? ChaosVkTexture.TYPE_1D : kind == KIND_3D ? ChaosVkTexture.TYPE_3D : ChaosVkTexture.TYPE_2D;
            ChaosGpuTextureFormat format = switch (scalar) {
                case FLOAT -> ChaosGpuTextureFormat.RGBA8;
                case INT -> ChaosGpuTextureFormat.RGBA32I;
                case UINT -> ChaosGpuTextureFormat.RGBA32UI;
            };
            this.fallbackTextures[index] = createImage("ChaosGpu fallback texture", type, format, 1, 1, 1, 1);
        }
        return this.fallbackTextures[index];
    }

    ChaosVkTexture fallbackTexelBuffer(ChaosVkSpirv.ScalarType scalar) {
        int index = scalar.ordinal();
        if (this.fallbackTexelBuffers[index] == null) {
            ChaosVkBuffer buffer = fallbackBuffer();
            ChaosVkTexture texture = ChaosVkTexture.buffer(this, "ChaosGpu fallback texel buffer");
            ChaosGpuTextureBufferFormat texelFormat = scalar == ChaosVkSpirv.ScalarType.FLOAT ? ChaosGpuTextureBufferFormat.RGBA32F : ChaosGpuTextureBufferFormat.RGBA32I;
            texture.attach(buffer, texelFormat);
            this.fallbackTexelBuffers[index] = texture;
        }
        return this.fallbackTexelBuffers[index];
    }

    @Override
    public ChaosGpuTimer createTimer(String label, int scopes, int markersPerFrame) {
        if (!supports(ChaosGpuFeature.TIMER_QUERY)) {
            throw new UnsupportedOperationException("GPU timer '" + label + "' needs timestamp queries");
        }
        return new ChaosVkTimer(this, label, scopes, markersPerFrame);
    }

    @Override
    public void countCommands(ChaosGpuCommandCounter counter) {
        this.commandCounter = counter;
    }

    @Override
    public void barrier(int barriers) {
        if (barriers == 0 || !this.written) return;
        long shaders = ChaosVkDevice.STAGE_VERTEX | ChaosVkDevice.STAGE_TESS_CONTROL | ChaosVkDevice.STAGE_TESS_EVALUATION | ChaosVkDevice.STAGE_GEOMETRY | ChaosVkDevice.STAGE_FRAGMENT | ChaosVkDevice.STAGE_COMPUTE;
        long srcStages = 0L;
        long srcAccess = 0L;
        long dstStages = 0L;
        long dstAccess = 0L;
        int shaderWriteBarriers = ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.SHADER_IMAGE_ACCESS | ChaosGpuBarrier.TEXTURE_FETCH | ChaosGpuBarrier.COMMAND | ChaosGpuBarrier.VERTEX_ATTRIB;
        if ((barriers & shaderWriteBarriers) != 0) {
            srcStages |= shaders;
            srcAccess |= ChaosVkDevice.ACCESS_SHADER_WRITE;
        }
        if ((barriers & (ChaosGpuBarrier.TEXTURE_UPDATE | ChaosGpuBarrier.BUFFER_UPDATE)) != 0) {
            srcStages |= ChaosVkDevice.STAGE_TRANSFER;
            srcAccess |= ChaosVkDevice.ACCESS_TRANSFER_WRITE;
        }
        if ((barriers & (ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.SHADER_IMAGE_ACCESS | ChaosGpuBarrier.BUFFER_UPDATE)) != 0) {
            dstStages |= shaders;
            dstAccess |= ChaosVkDevice.ACCESS_SHADER_READ | ChaosVkDevice.ACCESS_SHADER_WRITE | ChaosVkDevice.ACCESS_UNIFORM_READ;
        }
        if ((barriers & (ChaosGpuBarrier.TEXTURE_FETCH | ChaosGpuBarrier.TEXTURE_UPDATE)) != 0) {
            dstStages |= shaders;
            dstAccess |= ChaosVkDevice.ACCESS_SHADER_READ;
        }
        if ((barriers & (ChaosGpuBarrier.COMMAND | ChaosGpuBarrier.BUFFER_UPDATE)) != 0) {
            dstStages |= ChaosVkDevice.STAGE_DRAW_INDIRECT;
            dstAccess |= ChaosVkDevice.ACCESS_INDIRECT_READ;
        }
        if ((barriers & (ChaosGpuBarrier.VERTEX_ATTRIB | ChaosGpuBarrier.BUFFER_UPDATE)) != 0) {
            dstStages |= ChaosVkDevice.STAGE_VERTEX_INPUT;
            dstAccess |= ChaosVkDevice.ACCESS_VERTEX_READ | ChaosVkDevice.ACCESS_INDEX_READ;
        }
        if (dstStages == 0L) return;
        this.written = false;
        VkCommandBuffer commands = record();
        requireBarrier(srcStages, srcAccess, dstStages, dstAccess);
        flushBarriers(commands);
    }

    @Override
    public void finish() {
        this.pass.endRendering();
        device().submitAndWait();
    }

    @Override
    public void captureHostState(ChaosGpuHostState state, int parts) {
        state.parts(parts);
        state.value(HOST_SUSPENDED, ChaosVkHostPass.suspend(device().currentCommands()) ? 1 : 0);
    }

    @Override
    public void restoreHostState(ChaosGpuHostState state) {
        if (state.value(HOST_SUSPENDED) == 0) return;
        state.value(HOST_SUSPENDED, 0);
        ChaosVkHostPass.resumeLater(this.hostResumer);
    }

    @Override
    public void releaseVertexInput() {
    }

    @Override
    public void endFrame() {
    }

    @Override
    public void forgetHostBindings() {
    }

    @Override
    public void flushDeletions() {
        this.foreignTextures.clear();
    }

    @Override
    public void checkErrors(String stage) {
    }

    @Override
    public boolean failIfErrored(String stage) {
        return false;
    }
}

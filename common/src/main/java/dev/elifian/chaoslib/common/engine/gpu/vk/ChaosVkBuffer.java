//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import java.lang.ref.WeakReference;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCreateInfo;

final class ChaosVkBuffer extends ChaosVkResource implements ChaosGpuBuffer {
    private static final int USAGE = VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT | VK10.VK_BUFFER_USAGE_UNIFORM_TEXEL_BUFFER_BIT | VK10.VK_BUFFER_USAGE_STORAGE_TEXEL_BUFFER_BIT | VK10.VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT | VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK10.VK_BUFFER_USAGE_INDEX_BUFFER_BIT | VK10.VK_BUFFER_USAGE_VERTEX_BUFFER_BIT | VK10.VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT;

    final ChaosGpuBufferUsage usage;
    final List<ChaosVkTexture> views = new ArrayList<>(1);
    private final WeakReference<GpuBuffer> foreign;
    private HostView hostView;
    long handle;
    long allocation;
    long size;

    ChaosVkBuffer(ChaosVkExecutor owner, String label, long size, ChaosGpuBufferUsage usage) {
        super(owner, label);
        this.usage = usage;
        this.foreign = null;
        owner.device.check(allocate(size), "allocate buffer '" + label + "'");
    }

    ChaosVkBuffer(ChaosVkExecutor owner, GpuBuffer buffer) {
        super(owner, "minecraft buffer");
        this.usage = ChaosGpuBufferUsage.STATIC;
        this.foreign = new WeakReference<>(buffer);
        this.tracked = false;
        refreshForeign();
    }

    void refreshForeign() {
        GpuBuffer buffer = this.foreign.get();
        this.handle = ((VulkanGpuBuffer) buffer).vkBuffer();
        this.size = buffer.size();
    }

    GpuBuffer hostView() {
        if (this.foreign != null) return this.foreign.get();
        if (this.hostView == null || this.hostView.vkBuffer() != this.handle) this.hostView = new HostView(this);
        return this.hostView;
    }

    int allocate(long bytes) {
        ChaosVkDevice device = this.owner.device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(Math.max(bytes, 4L))
                    .usage(USAGE)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE);
            VmaAllocationCreateInfo allocationInfo = VmaAllocationCreateInfo.calloc(stack).usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
            LongBuffer buffer = stack.callocLong(1);
            PointerBuffer memory = stack.callocPointer(1);
            int result = Vma.vmaCreateBuffer(device.vma, bufferInfo, allocationInfo, buffer, memory, null);
            if (result != VK10.VK_SUCCESS) return result;
            this.handle = buffer.get(0);
            this.allocation = memory.get(0);
            this.size = bytes;
            device.label(VK10.VK_OBJECT_TYPE_BUFFER, this.handle, this.label);
            return result;
        }
    }

    void release() {
        long buffer = this.handle;
        long memory = this.allocation;
        long vma = this.owner.device.vma;
        this.owner.device.destroyLater(() -> Vma.vmaDestroyBuffer(vma, buffer, memory));
    }

    @Override
    public long size() {
        return this.size;
    }

    @Override
    public ChaosGpuBufferUsage usage() {
        return this.usage;
    }

    @Override
    void onClose() {
        this.views.clear();
        if (this.foreign == null) release();
    }

    private static final class HostView extends VulkanGpuBuffer {
        private static final int USAGE = GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_COPY_SRC | GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER;

        private final ChaosVkBuffer buffer;

        HostView(ChaosVkBuffer buffer) {
            super(buffer.handle, USAGE, Math.max(buffer.size, 4L));
            this.buffer = buffer;
        }

        @Override
        public boolean isClosed() {
            return this.buffer.isClosed() || this.buffer.handle != vkBuffer();
        }

        @Override
        public GpuBufferSlice.MappedView map(long offset, long length, boolean read, boolean write) {
            throw new UnsupportedOperationException("ChaosLib buffer '" + this.buffer.label + "' is not host-mappable");
        }

        @Override
        public void close() {
        }

        @Override
        public void destroy() {
        }
    }
}

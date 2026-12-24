//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferMemoryBarrier2;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier2;

/**
 * Image and buffer barriers queued for the executor's next pipeline barrier. The structs live as long as the executor
 * and only grow, so queueing allocates nothing once warm. Images keep the GENERAL layout.
 */
final class ChaosVkResourceBarriers {
    private static final int INITIAL_CAPACITY = 8;

    private VkImageMemoryBarrier2.Buffer images = VkImageMemoryBarrier2.calloc(INITIAL_CAPACITY);
    private VkBufferMemoryBarrier2.Buffer buffers = VkBufferMemoryBarrier2.calloc(INITIAL_CAPACITY);
    private int imageCount;
    private int bufferCount;

    boolean isEmpty() {
        return this.imageCount == 0 && this.bufferCount == 0;
    }

    void image(ChaosVkTexture texture, long srcStages, long srcAccess, long dstStages, long dstAccess) {
        if (this.imageCount == this.images.capacity()) {
            VkImageMemoryBarrier2.Buffer grown = VkImageMemoryBarrier2.calloc(this.imageCount * 2);
            MemoryUtil.memCopy(this.images.address(), grown.address(), (long) this.imageCount * VkImageMemoryBarrier2.SIZEOF);
            this.images.free();
            this.images = grown;
        }
        VkImageMemoryBarrier2 barrier = this.images.get(this.imageCount++)
                .sType$Default()
                .srcStageMask(srcStages)
                .srcAccessMask(srcAccess)
                .dstStageMask(dstStages)
                .dstAccessMask(dstAccess)
                .oldLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                .newLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .image(texture.image);
        barrier.subresourceRange().set(texture.aspect, texture.baseLevel, texture.levels, texture.baseLayer, texture.layers);
    }

    void buffer(long handle, long srcStages, long srcAccess, long dstStages, long dstAccess) {
        if (this.bufferCount == this.buffers.capacity()) {
            VkBufferMemoryBarrier2.Buffer grown = VkBufferMemoryBarrier2.calloc(this.bufferCount * 2);
            MemoryUtil.memCopy(this.buffers.address(), grown.address(), (long) this.bufferCount * VkBufferMemoryBarrier2.SIZEOF);
            this.buffers.free();
            this.buffers = grown;
        }
        this.buffers.get(this.bufferCount++)
                .sType$Default()
                .srcStageMask(srcStages)
                .srcAccessMask(srcAccess)
                .dstStageMask(dstStages)
                .dstAccessMask(dstAccess)
                .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .buffer(handle)
                .offset(0L)
                .size(VK10.VK_WHOLE_SIZE);
    }

    /** Points {@code dependency} at the queued barriers; they stay valid until {@link #clear()}. */
    void addTo(VkDependencyInfo dependency) {
        if (this.imageCount > 0) dependency.pImageMemoryBarriers(this.images.limit(this.imageCount));
        if (this.bufferCount > 0) dependency.pBufferMemoryBarriers(this.buffers.limit(this.bufferCount));
    }

    void clear() {
        this.imageCount = 0;
        this.bufferCount = 0;
        this.images.clear();
        this.buffers.clear();
    }
}

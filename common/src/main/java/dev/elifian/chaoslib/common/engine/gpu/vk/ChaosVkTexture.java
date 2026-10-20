//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import java.nio.LongBuffer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkImageViewCreateInfo;

final class ChaosVkTexture extends ChaosVkResource implements ChaosGpuTexture {
    static final int TYPE_1D = 0;
    static final int TYPE_2D = 1;
    static final int TYPE_3D = 2;
    static final int TYPE_BUFFER = 3;

    final int type;
    final boolean owned;
    ChaosGpuTextureFormat format;
    int vkFormat;
    int aspect = VK10.VK_IMAGE_ASPECT_COLOR_BIT;
    int width;
    int height;
    int depth = 1;
    int levels = 1;
    boolean attachable;
    boolean opaqueAlpha;
    long image;
    long allocation;
    long view;
    long sampledView;
    long[] levelViews;
    long sampler;
    ChaosGpuSampler appliedSampler;
    ChaosGpuSampler samplerState = ChaosGpuSampler.NEAREST_CLAMP;
    boolean samplerReversed;
    VulkanGpuTextureView foreign;
    GpuTexture hostTexture;
    ChaosVkBuffer source;
    ChaosGpuTextureBufferFormat bufferFormat;

    private ChaosVkTexture(ChaosVkExecutor owner, String label, int type, boolean owned) {
        super(owner, label);
        this.type = type;
        this.owned = owned;
    }

    static ChaosVkTexture image(ChaosVkExecutor owner, String label, int type, ChaosGpuTextureFormat format, int width, int height, int depth, int levels) {
        ChaosVkTexture texture = new ChaosVkTexture(owner, label, type, true);
        ChaosVkDevice device = owner.device;
        texture.format = format;
        texture.vkFormat = ChaosVkDevice.format(format);
        texture.aspect = ChaosVkDevice.aspect(format);
        texture.width = width;
        texture.height = height;
        texture.depth = depth;
        texture.levels = levels;
        int usage = usage(device, format, texture.vkFormat, type);
        texture.attachable = (usage & VK10.VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT) != 0;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .imageType(type == TYPE_1D ? VK10.VK_IMAGE_TYPE_1D : type == TYPE_3D ? VK10.VK_IMAGE_TYPE_3D : VK10.VK_IMAGE_TYPE_2D)
                    .mipLevels(levels)
                    .arrayLayers(1)
                    .format(texture.vkFormat)
                    .tiling(VK10.VK_IMAGE_TILING_OPTIMAL)
                    .initialLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED)
                    .usage(usage)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE)
                    .samples(VK10.VK_SAMPLE_COUNT_1_BIT);
            imageInfo.extent().set(width, height, depth);
            VmaAllocationCreateInfo allocationInfo = VmaAllocationCreateInfo.calloc(stack).usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
            LongBuffer imageHandle = stack.callocLong(1);
            PointerBuffer memory = stack.callocPointer(1);
            device.check(Vma.vmaCreateImage(device.vma, imageInfo, allocationInfo, imageHandle, memory, null), "create image '" + label + "'");
            texture.image = imageHandle.get(0);
            texture.allocation = memory.get(0);
            device.label(VK10.VK_OBJECT_TYPE_IMAGE, texture.image, label);

            VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack)
                    .sType$Default()
                    .oldLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED)
                    .newLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                    .dstAccessMask(VK10.VK_ACCESS_MEMORY_READ_BIT | VK10.VK_ACCESS_MEMORY_WRITE_BIT)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .image(texture.image);
            barrier.subresourceRange().set(texture.aspect, 0, levels, 0, 1);
            VK10.vkCmdPipelineBarrier(device.initCommands(), VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK10.VK_PIPELINE_STAGE_ALL_COMMANDS_BIT, 0, null, null, barrier);
        }
        texture.view = texture.createView(0, levels, false);
        texture.opaqueAlpha = ChaosVkDevice.promotesAlpha(format);
        texture.sampledView = texture.opaqueAlpha ? texture.createView(0, levels, true) : texture.view;
        return texture;
    }

    static ChaosVkTexture buffer(ChaosVkExecutor owner, String label) {
        return new ChaosVkTexture(owner, label, TYPE_BUFFER, true);
    }

    static ChaosVkTexture foreign(ChaosVkExecutor owner, VulkanGpuTextureView view) {
        ChaosVkTexture texture = new ChaosVkTexture(owner, view.texture().getLabel(), TYPE_2D, false);
        texture.foreign = view;
        texture.tracked = false;
        texture.refreshForeign();
        return texture;
    }

    void refreshForeign() {
        VulkanGpuTextureView foreignView = this.foreign;
        this.image = foreignView.texture().vkImage();
        this.view = foreignView.vkImageView();
        this.sampledView = this.view;
        this.vkFormat = VulkanConst.toVk(foreignView.texture().getFormat());
        this.aspect = foreignView.texture().getFormat().hasColorAspect() ? VK10.VK_IMAGE_ASPECT_COLOR_BIT : VK10.VK_IMAGE_ASPECT_DEPTH_BIT;
        this.width = foreignView.getWidth(0);
        this.height = foreignView.getHeight(0);
        this.levels = foreignView.mipLevels();
    }

    boolean isDepth() {
        return this.aspect != VK10.VK_IMAGE_ASPECT_COLOR_BIT;
    }

    long levelView(int level) {
        if (level == 0 && this.levels == 1) return this.view;
        if (this.levelViews == null) this.levelViews = new long[this.levels];
        if (this.levelViews[level] == 0L) this.levelViews[level] = createView(level, 1, false);
        return this.levelViews[level];
    }

    private long createView(int baseLevel, int levelCount, boolean opaqueAlpha) {
        ChaosVkDevice device = this.owner.device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(this.image)
                    .viewType(this.type == TYPE_1D ? VK10.VK_IMAGE_VIEW_TYPE_1D : this.type == TYPE_3D ? VK10.VK_IMAGE_VIEW_TYPE_3D : VK10.VK_IMAGE_VIEW_TYPE_2D)
                    .format(this.vkFormat);
            if (opaqueAlpha) viewInfo.components().a(VK10.VK_COMPONENT_SWIZZLE_ONE);
            viewInfo.subresourceRange().set(this.aspect, baseLevel, levelCount, 0, 1);
            LongBuffer imageView = stack.callocLong(1);
            device.check(VK10.vkCreateImageView(device.vk, viewInfo, null, imageView), "create image view '" + this.label + "'");
            device.label(VK10.VK_OBJECT_TYPE_IMAGE_VIEW, imageView.get(0), this.label);
            return imageView.get(0);
        }
    }

    ChaosVkResource syncTarget() {
        return this.type == TYPE_BUFFER ? this.source : this;
    }

    void attach(ChaosVkBuffer buffer, ChaosGpuTextureBufferFormat format) {
        releaseBufferView();
        if (this.source != null) this.source.views.remove(this);
        this.source = buffer;
        this.bufferFormat = format;
        if (buffer == null) return;
        buffer.views.add(this);
        rebuildBufferView();
    }

    void rebuildBufferView() {
        releaseBufferView();
        ChaosVkDevice device = this.owner.device;
        this.vkFormat = ChaosVkDevice.format(this.bufferFormat);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferViewCreateInfo viewInfo = VkBufferViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .buffer(this.source.handle)
                    .format(this.vkFormat)
                    .offset(0L)
                    .range(VK10.VK_WHOLE_SIZE);
            LongBuffer bufferView = stack.callocLong(1);
            device.check(VK10.vkCreateBufferView(device.vk, viewInfo, null, bufferView), "create buffer view '" + this.label + "'");
            this.view = bufferView.get(0);
        }
    }

    private void releaseBufferView() {
        long bufferView = this.view;
        if (bufferView == 0L) return;
        this.view = 0L;
        ChaosVkDevice device = this.owner.device;
        device.destroyLater(() -> VK10.vkDestroyBufferView(device.vk, bufferView, null));
    }

    @Override
    public int width() {
        return this.width;
    }

    @Override
    public int height() {
        return this.height;
    }

    @Override
    void onClose() {
        if (this.hostTexture != null) {
            this.owner.forgetForeign(this.foreign);
            this.foreign.close();
            this.hostTexture.close();
            this.hostTexture = null;
            return;
        }
        if (!this.owned) return;
        ChaosVkDevice device = this.owner.device;
        if (this.type == TYPE_BUFFER) {
            if (this.source != null) {
                this.source.views.remove(this);
                this.source = null;
            }
            releaseBufferView();
            return;
        }
        long image = this.image;
        long memory = this.allocation;
        long imageView = this.view;
        long opaqueView = this.sampledView;
        long[] views = this.levelViews;
        device.destroyLater(() -> {
            if (views != null) {
                for (long levelView : views) {
                    if (levelView != 0L) VK10.vkDestroyImageView(device.vk, levelView, null);
                }
            }
            VK10.vkDestroyImageView(device.vk, imageView, null);
            if (opaqueView != imageView) VK10.vkDestroyImageView(device.vk, opaqueView, null);
            Vma.vmaDestroyImage(device.vma, image, memory);
        });
    }

    private static int usage(ChaosVkDevice device, ChaosGpuTextureFormat format, int vkFormat, int type) {
        int usage = VK10.VK_IMAGE_USAGE_TRANSFER_SRC_BIT | VK10.VK_IMAGE_USAGE_TRANSFER_DST_BIT | VK10.VK_IMAGE_USAGE_SAMPLED_BIT;
        if (format.isDepth()) return usage | VK10.VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT;
        if (type == TYPE_2D && device.supportsOptimal(vkFormat, VK10.VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT)) {
            usage |= VK10.VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
        }
        if (device.supportsOptimal(vkFormat, VK10.VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT)) {
            usage |= VK10.VK_IMAGE_USAGE_STORAGE_BIT;
        }
        return usage;
    }
}

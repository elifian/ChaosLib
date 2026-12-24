//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureViewDescriptor;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.List;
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
    static final int TYPE_2D_ARRAY = 4;
    static final int TYPE_CUBE = 5;

    final int type;
    final boolean owned;
    ChaosGpuTextureFormat format;
    int vkFormat;
    int aspect = VK10.VK_IMAGE_ASPECT_COLOR_BIT;
    int width;
    int height;
    int depth = 1;
    int levels = 1;
    int layers = 1;
    /** First mip level and array layer of the image this texture covers; non-zero only for views. */
    int baseLevel;
    int baseLayer;
    /** The texture owning the image when this one is a view of it; views share its image and its sync state. */
    ChaosVkTexture parent;
    private ChaosVkTexture[] attachmentViews;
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
    /** Cached descriptor render targets attaching this texture; they close with it. */
    List<ChaosVkRenderTarget> passTargets;

    private ChaosVkTexture(ChaosVkExecutor owner, String label, int type, boolean owned) {
        super(owner, label);
        this.type = type;
        this.owned = owned;
    }

    static ChaosVkTexture image(ChaosVkExecutor owner, String label, int type, ChaosGpuTextureFormat format, int width, int height, int depth, int layers, int levels) {
        ChaosVkTexture texture = new ChaosVkTexture(owner, label, type, true);
        ChaosVkDevice device = owner.device;
        texture.format = format;
        texture.vkFormat = ChaosVkDevice.format(format);
        texture.aspect = ChaosVkDevice.aspect(format);
        texture.width = width;
        texture.height = height;
        texture.depth = depth;
        texture.levels = levels;
        texture.layers = layers;
        int usage = usage(device, format, texture.vkFormat, type);
        texture.attachable = (usage & VK10.VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT) != 0;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(type == TYPE_CUBE ? VK10.VK_IMAGE_CREATE_CUBE_COMPATIBLE_BIT : 0)
                    .imageType(type == TYPE_1D ? VK10.VK_IMAGE_TYPE_1D : type == TYPE_3D ? VK10.VK_IMAGE_TYPE_3D : VK10.VK_IMAGE_TYPE_2D)
                    .mipLevels(levels)
                    .arrayLayers(layers)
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
            barrier.subresourceRange().set(texture.aspect, 0, levels, 0, layers);
            VK10.vkCmdPipelineBarrier(device.initCommands(), VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK10.VK_PIPELINE_STAGE_ALL_COMMANDS_BIT, 0, null, null, barrier);
        }
        texture.view = texture.createView(viewType(type), 0, levels, 0, layers, false);
        texture.opaqueAlpha = ChaosVkDevice.promotesAlpha(format);
        texture.sampledView = texture.opaqueAlpha ? texture.createView(viewType(type), 0, levels, 0, layers, true) : texture.view;
        return texture;
    }

    static int type(ChaosGpuTextureType type) {
        return switch (type) {
            case TEXTURE_1D -> TYPE_1D;
            case TEXTURE_2D -> TYPE_2D;
            case TEXTURE_2D_ARRAY -> TYPE_2D_ARRAY;
            case TEXTURE_CUBE -> TYPE_CUBE;
            case TEXTURE_3D -> TYPE_3D;
        };
    }

    private static ChaosGpuTextureType textureType(int type) {
        return switch (type) {
            case TYPE_1D -> ChaosGpuTextureType.TEXTURE_1D;
            case TYPE_2D_ARRAY -> ChaosGpuTextureType.TEXTURE_2D_ARRAY;
            case TYPE_CUBE -> ChaosGpuTextureType.TEXTURE_CUBE;
            case TYPE_3D -> ChaosGpuTextureType.TEXTURE_3D;
            default -> ChaosGpuTextureType.TEXTURE_2D;
        };
    }

    private static int viewType(int type) {
        return switch (type) {
            case TYPE_1D -> VK10.VK_IMAGE_VIEW_TYPE_1D;
            case TYPE_3D -> VK10.VK_IMAGE_VIEW_TYPE_3D;
            case TYPE_2D_ARRAY -> VK10.VK_IMAGE_VIEW_TYPE_2D_ARRAY;
            case TYPE_CUBE -> VK10.VK_IMAGE_VIEW_TYPE_CUBE;
            default -> VK10.VK_IMAGE_VIEW_TYPE_2D;
        };
    }

    /** A view of part of this owned texture with its own image view, sharing image, sampler and sync state. */
    ChaosVkTexture view(ChaosGpuTextureViewDescriptor descriptor) {
        ChaosVkTexture root = this.parent == null ? this : this.parent;
        if (root.foreign != null || root.type == TYPE_BUFFER) {
            throw new IllegalArgumentException("Texture '" + this.label + "' has no ChaosGpu image to view");
        }
        ChaosVkTexture view = new ChaosVkTexture(this.owner, this.label + ".view", type(descriptor.type()), this.owned);
        view.parent = root;
        view.image = root.image;
        view.format = root.format;
        view.vkFormat = root.vkFormat;
        view.aspect = root.aspect;
        view.attachable = root.attachable;
        view.opaqueAlpha = root.opaqueAlpha;
        view.baseLevel = this.baseLevel + descriptor.baseLevel();
        view.levels = descriptor.levelCount();
        view.baseLayer = this.baseLayer + descriptor.baseLayer();
        view.layers = descriptor.layerCount();
        view.width = ChaosGpuTextureDescriptor.levelSize(root.width, view.baseLevel);
        view.height = ChaosGpuTextureDescriptor.levelSize(root.height, view.baseLevel);
        view.depth = view.type == TYPE_3D ? ChaosGpuTextureDescriptor.levelSize(root.depth, view.baseLevel) : 1;
        view.sampler = this.sampler;
        view.samplerState = this.samplerState;
        view.samplerReversed = this.samplerReversed;
        int vkViewType = viewType(view.type);
        view.view = view.createView(vkViewType, view.baseLevel, view.levels, view.baseLayer, view.layers, false);
        view.sampledView = view.opaqueAlpha ? view.createView(vkViewType, view.baseLevel, view.levels, view.baseLayer, view.layers, true) : view.view;
        return view;
    }

    boolean coversWhole(ChaosGpuTextureViewDescriptor descriptor) {
        return this.parent == null && descriptor.coversWhole(textureType(this.type), this.levels, this.layers);
    }

    /** The texture to render into at {@code level} and {@code layer}: itself when it has one level and layer, else a cached single-subresource view. */
    ChaosVkTexture attachment(int level, int layer) {
        if (this.levels == 1 && this.layers == 1 && level == 0 && layer == 0 && this.type != TYPE_3D) return this;
        if (this.type == TYPE_3D) throw new UnsupportedOperationException("Vulkan render passes cannot attach slices of 3D texture '" + this.label + "'");
        if (this.foreign != null) throw new UnsupportedOperationException("Render passes attach only level 0 of host texture '" + this.label + "'");
        if (this.attachmentViews == null) this.attachmentViews = new ChaosVkTexture[this.levels * this.layers];
        int index = level * this.layers + layer;
        ChaosVkTexture cached = this.attachmentViews[index];
        if (cached != null) return cached;
        cached = view(ChaosGpuTextureViewDescriptor.layer(layer, level, 1));
        this.attachmentViews[index] = cached;
        return cached;
    }

    @Override
    void use(long stages, long access, boolean write) {
        if (this.parent != null) this.parent.use(stages, access, write);
        else super.use(stages, access, write);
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

    void rememberPassTarget(ChaosVkRenderTarget target) {
        if (this.passTargets == null) this.passTargets = new ArrayList<>(2);
        if (!this.passTargets.contains(target)) this.passTargets.add(target);
    }

    void forgetPassTarget(ChaosVkRenderTarget target) {
        if (this.passTargets != null) this.passTargets.remove(target);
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

    /** Foreign textures carry no ChaosGpu format, so they answer from the host format. */
    boolean isInteger() {
        if (this.format != null) return this.format.isInteger();
        GpuFormat.ComponentType components = this.foreign.texture().getFormat().componentType();
        return switch (components) {
            case UINT_8, SINT_8, UINT_16, SINT_16, UINT_32, SINT_32 -> true;
            default -> false;
        };
    }

    boolean isDepth() {
        return this.aspect != VK10.VK_IMAGE_ASPECT_COLOR_BIT;
    }

    long levelView(int level) {
        if (level == 0 && this.levels == 1) return this.view;
        if (this.levelViews == null) this.levelViews = new long[this.levels];
        if (this.levelViews[level] == 0L) this.levelViews[level] = createView(viewType(this.type), this.baseLevel + level, 1, this.baseLayer, this.layers, false);
        return this.levelViews[level];
    }

    private long createView(int viewType, int baseLevel, int levelCount, int baseLayer, int layerCount, boolean opaqueAlpha) {
        ChaosVkDevice device = this.owner.device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(this.image)
                    .viewType(viewType)
                    .format(this.vkFormat);
            if (opaqueAlpha) viewInfo.components().a(VK10.VK_COMPONENT_SWIZZLE_ONE);
            viewInfo.subresourceRange().set(this.aspect, baseLevel, levelCount, baseLayer, layerCount);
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
        // Closing a target removes it from this list.
        if (this.passTargets != null) {
            while (!this.passTargets.isEmpty()) this.passTargets.getLast().close();
        }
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
        if (this.attachmentViews != null) {
            for (ChaosVkTexture attachmentView : this.attachmentViews) {
                if (attachmentView != null) attachmentView.close();
            }
        }
        boolean ownsImage = this.parent == null;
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
            if (ownsImage) Vma.vmaDestroyImage(device.vma, image, memory);
        });
    }

    private static int usage(ChaosVkDevice device, ChaosGpuTextureFormat format, int vkFormat, int type) {
        int usage = VK10.VK_IMAGE_USAGE_TRANSFER_SRC_BIT | VK10.VK_IMAGE_USAGE_TRANSFER_DST_BIT | VK10.VK_IMAGE_USAGE_SAMPLED_BIT;
        if (format.isDepth()) return usage | VK10.VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT;
        boolean isLayered2D = type == TYPE_2D || type == TYPE_2D_ARRAY || type == TYPE_CUBE;
        if (isLayered2D && device.supportsOptimal(vkFormat, VK10.VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT)) {
            usage |= VK10.VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
        }
        if (device.supportsOptimal(vkFormat, VK10.VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT)) {
            usage |= VK10.VK_IMAGE_USAGE_STORAGE_BIT;
        }
        return usage;
    }
}

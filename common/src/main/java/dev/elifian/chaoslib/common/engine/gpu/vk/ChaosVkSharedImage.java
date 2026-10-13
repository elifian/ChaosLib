package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import org.lwjgl.opengl.EXTMemoryObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkExportMemoryAllocateInfo;
import org.lwjgl.vulkan.VkExternalMemoryImageCreateInfo;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageSubresourceRange;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryDedicatedAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;

import static org.lwjgl.vulkan.VK10.*;

final class ChaosVkSharedImage extends ChaosVkShared {
    final long image;
    final int glTexture;
    final ChaosGpuTextureFormat format;
    final int levels;
    final int aspect;
    final long sampledView;
    private final long[] storageViews;
    private final long memory;
    private final int glMemory;

    private ChaosVkSharedImage(long image, long memory, int glMemory, int glTexture, ChaosGpuTextureFormat format,
                               int levels, int aspect, long sampledView, boolean storage) {
        this.image = image;
        this.memory = memory;
        this.glMemory = glMemory;
        this.glTexture = glTexture;
        this.format = format;
        this.levels = levels;
        this.aspect = aspect;
        this.sampledView = sampledView;
        this.storageViews = storage ? new long[levels] : null;
    }

    static ChaosVkSharedImage create(ChaosVkDevice device, ChaosGpuTextureFormat format, int width, int height,
                                     int levels) throws ChaosVkException {
        int vulkanFormat = vulkanFormat(format);
        if (vulkanFormat == VK_FORMAT_UNDEFINED) {
            throw new ChaosVkException(format + " has no Vulkan layout OpenGL shares");
        }
        boolean depth = format.isDepth();
        int aspect = depth ? VK_IMAGE_ASPECT_DEPTH_BIT : VK_IMAGE_ASPECT_COLOR_BIT;
        long image = 0L;
        long memory = 0L;
        long view = 0L;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkFormatProperties properties = VkFormatProperties.malloc(stack);
            vkGetPhysicalDeviceFormatProperties(device.physical, vulkanFormat, properties);
            int features = properties.optimalTilingFeatures();
            if ((features & VK_FORMAT_FEATURE_SAMPLED_IMAGE_BIT) == 0) {
                throw new ChaosVkException(format + " cannot be sampled by Vulkan");
            }
            int usage = VK_IMAGE_USAGE_SAMPLED_BIT | VK_IMAGE_USAGE_TRANSFER_SRC_BIT | VK_IMAGE_USAGE_TRANSFER_DST_BIT;
            boolean storage = !depth && (features & VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT) != 0;
            if (storage) {
                usage |= VK_IMAGE_USAGE_STORAGE_BIT;
            }
            if (depth && (features & VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT) != 0) {
                usage |= VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT;
            }
            if (!depth && (features & VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT) != 0) {
                usage |= VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
            }
            VkExternalMemoryImageCreateInfo external = VkExternalMemoryImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .handleTypes(device.externalMemoryHandleType());
            VkImageCreateInfo info = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .pNext(external.address())
                    .imageType(VK_IMAGE_TYPE_2D)
                    .format(vulkanFormat)
                    .mipLevels(levels)
                    .arrayLayers(1)
                    .samples(VK_SAMPLE_COUNT_1_BIT)
                    .tiling(VK_IMAGE_TILING_OPTIMAL)
                    .usage(usage)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE)
                    .initialLayout(VK_IMAGE_LAYOUT_UNDEFINED);
            info.extent().set(width, height, 1);
            long[] handle = new long[1];
            ChaosVkDevice.check(vkCreateImage(device.device, info, null, handle), "vkCreateImage");
            image = handle[0];

            VkMemoryRequirements requirements = VkMemoryRequirements.malloc(stack);
            vkGetImageMemoryRequirements(device.device, image, requirements);
            int type = device.memoryType(requirements.memoryTypeBits(), VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            if (type < 0) {
                throw new ChaosVkException("no device-local memory for a shared image");
            }
            VkMemoryDedicatedAllocateInfo dedicated = VkMemoryDedicatedAllocateInfo.calloc(stack)
                    .sType$Default()
                    .image(image);
            VkExportMemoryAllocateInfo export = VkExportMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .pNext(dedicated.address())
                    .handleTypes(device.externalMemoryHandleType());
            VkMemoryAllocateInfo allocation = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .pNext(export.address())
                    .allocationSize(requirements.size())
                    .memoryTypeIndex(type);
            ChaosVkDevice.check(vkAllocateMemory(device.device, allocation, null, handle), "vkAllocateMemory");
            memory = handle[0];
            ChaosVkDevice.check(vkBindImageMemory(device.device, image, memory, 0L), "vkBindImageMemory");
            view = createView(device, image, vulkanFormat, aspect, 0, levels);

            int glMemory = device.importMemory(memory, requirements.size(), true);
            int glTexture = GL45C.glCreateTextures(GL11.GL_TEXTURE_2D);
            GL45C.glTextureParameteri(glTexture, EXTMemoryObject.GL_TEXTURE_TILING_EXT,
                    EXTMemoryObject.GL_OPTIMAL_TILING_EXT);
            EXTMemoryObject.glTextureStorageMem2DEXT(glTexture, levels, ChaosGlInterop.internalFormat(format), width,
                    height, glMemory, 0L);
            return new ChaosVkSharedImage(image, memory, glMemory, glTexture, format, levels, aspect, view, storage);
        } catch (ChaosVkException failure) {
            if (view != 0L) {
                vkDestroyImageView(device.device, view, null);
            }
            if (image != 0L) {
                vkDestroyImage(device.device, image, null);
            }
            if (memory != 0L) {
                vkFreeMemory(device.device, memory, null);
            }
            throw failure;
        }
    }

    long storageView(ChaosVkDevice device, int level) throws ChaosVkException {
        if (this.storageViews == null || level < 0 || level >= this.levels) {
            return 0L;
        }
        if (this.storageViews[level] == 0L) {
            this.storageViews[level] = createView(device, this.image, vulkanFormat(this.format), this.aspect, level, 1);
        }
        return this.storageViews[level];
    }

    VkImageSubresourceRange range(VkImageSubresourceRange range) {
        return range.aspectMask(this.aspect).baseMipLevel(0).levelCount(this.levels).baseArrayLayer(0).layerCount(1);
    }

    private static long createView(ChaosVkDevice device, long image, int format, int aspect, int level, int levels)
            throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo info = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(image)
                    .viewType(VK_IMAGE_VIEW_TYPE_2D)
                    .format(format);
            info.subresourceRange().aspectMask(aspect).baseMipLevel(level).levelCount(levels).baseArrayLayer(0)
                    .layerCount(1);
            long[] view = new long[1];
            ChaosVkDevice.check(vkCreateImageView(device.device, info, null, view), "vkCreateImageView");
            return view[0];
        }
    }

    void destroy(ChaosVkDevice device) {
        if (this.storageViews != null) {
            for (long view : this.storageViews) {
                if (view != 0L) {
                    vkDestroyImageView(device.device, view, null);
                }
            }
        }
        vkDestroyImageView(device.device, this.sampledView, null);
        EXTMemoryObject.glDeleteMemoryObjectsEXT(this.glMemory);
        vkDestroyImage(device.device, this.image, null);
        vkFreeMemory(device.device, this.memory, null);
    }

    static int vulkanFormat(ChaosGpuTextureFormat format) {
        return switch (format) {
            case R8 -> VK_FORMAT_R8_UNORM;
            case R8UI -> VK_FORMAT_R8_UINT;
            case R8I -> VK_FORMAT_R8_SINT;
            case R16 -> VK_FORMAT_R16_UNORM;
            case R16UI -> VK_FORMAT_R16_UINT;
            case R16F -> VK_FORMAT_R16_SFLOAT;
            case R32F -> VK_FORMAT_R32_SFLOAT;
            case R32UI -> VK_FORMAT_R32_UINT;
            case R32I -> VK_FORMAT_R32_SINT;
            case RG8 -> VK_FORMAT_R8G8_UNORM;
            case RG16 -> VK_FORMAT_R16G16_UNORM;
            case RG16F -> VK_FORMAT_R16G16_SFLOAT;
            case RG32F -> VK_FORMAT_R32G32_SFLOAT;
            case R11F_G11F_B10F -> VK_FORMAT_B10G11R11_UFLOAT_PACK32;
            case RGB10_A2 -> VK_FORMAT_A2B10G10R10_UNORM_PACK32;
            case RGBA8 -> VK_FORMAT_R8G8B8A8_UNORM;
            case RGBA8_SNORM -> VK_FORMAT_R8G8B8A8_SNORM;
            case RGBA8UI -> VK_FORMAT_R8G8B8A8_UINT;
            case RGBA16 -> VK_FORMAT_R16G16B16A16_UNORM;
            case RGBA16F -> VK_FORMAT_R16G16B16A16_SFLOAT;
            case RGBA16UI -> VK_FORMAT_R16G16B16A16_UINT;
            case RGBA32F -> VK_FORMAT_R32G32B32A32_SFLOAT;
            case RGBA32UI -> VK_FORMAT_R32G32B32A32_UINT;
            case RGBA32I -> VK_FORMAT_R32G32B32A32_SINT;
            case DEPTH32F -> VK_FORMAT_D32_SFLOAT;
            case RGB8, RGB16, RGB16F, RGB32F, DEPTH24, DEPTH24_STENCIL8 -> VK_FORMAT_UNDEFINED;
        };
    }
}

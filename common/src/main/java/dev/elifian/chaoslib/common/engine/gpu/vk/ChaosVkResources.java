package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;
import org.lwjgl.vulkan.VkClearColorValue;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkImageSubresourceRange;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;
import org.lwjgl.vulkan.VkSamplerCreateInfo;

import static org.lwjgl.vulkan.VK10.*;

final class ChaosVkResources implements AutoCloseable {
    static final long EMPTY_STORAGE_BYTES = 256L;

    private final ChaosVkDevice device;
    private final ChaosVkQueue queue;
    final long emptyStorage;
    private final long emptyStorageMemory;
    private final long emptyImage;
    private final long emptyImageMemory;
    private final long emptyView;
    final long sampler;
    private boolean emptyImageCleared;
    private final Map<ChaosVkSharedBuffer, Map<ChaosGpuTextureBufferFormat, Long>> texelViews = new HashMap<>();
    private final Map<ChaosGpuSampler, Long> samplers = new HashMap<>();

    ChaosVkResources(ChaosVkDevice device, ChaosVkQueue queue) throws ChaosVkException {
        this.device = device;
        this.queue = queue;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long[] handle = new long[1];
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(EMPTY_STORAGE_BYTES)
                    .usage(VK_BUFFER_USAGE_STORAGE_BUFFER_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE);
            ChaosVkDevice.check(vkCreateBuffer(device.device, bufferInfo, null, handle), "vkCreateBuffer");
            this.emptyStorage = handle[0];
            VkMemoryRequirements requirements = VkMemoryRequirements.malloc(stack);
            vkGetBufferMemoryRequirements(device.device, this.emptyStorage, requirements);
            this.emptyStorageMemory = allocate(requirements);
            vkBindBufferMemory(device.device, this.emptyStorage, this.emptyStorageMemory, 0L);

            VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .imageType(VK_IMAGE_TYPE_2D)
                    .format(VK_FORMAT_R8G8B8A8_UNORM)
                    .mipLevels(1)
                    .arrayLayers(1)
                    .samples(VK_SAMPLE_COUNT_1_BIT)
                    .tiling(VK_IMAGE_TILING_OPTIMAL)
                    .usage(VK_IMAGE_USAGE_SAMPLED_BIT | VK_IMAGE_USAGE_TRANSFER_DST_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE)
                    .initialLayout(VK_IMAGE_LAYOUT_UNDEFINED);
            imageInfo.extent().set(1, 1, 1);
            ChaosVkDevice.check(vkCreateImage(device.device, imageInfo, null, handle), "vkCreateImage");
            this.emptyImage = handle[0];
            vkGetImageMemoryRequirements(device.device, this.emptyImage, requirements);
            this.emptyImageMemory = allocate(requirements);
            vkBindImageMemory(device.device, this.emptyImage, this.emptyImageMemory, 0L);

            VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(this.emptyImage)
                    .viewType(VK_IMAGE_VIEW_TYPE_2D)
                    .format(VK_FORMAT_R8G8B8A8_UNORM);
            colorRange(viewInfo.subresourceRange());
            ChaosVkDevice.check(vkCreateImageView(device.device, viewInfo, null, handle), "vkCreateImageView");
            this.emptyView = handle[0];

            VkSamplerCreateInfo samplerInfo = VkSamplerCreateInfo.calloc(stack)
                    .sType$Default()
                    .magFilter(VK_FILTER_NEAREST)
                    .minFilter(VK_FILTER_NEAREST)
                    .mipmapMode(VK_SAMPLER_MIPMAP_MODE_NEAREST)
                    .addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .maxLod(VK_LOD_CLAMP_NONE);
            ChaosVkDevice.check(vkCreateSampler(device.device, samplerInfo, null, handle), "vkCreateSampler");
            this.sampler = handle[0];
        }
    }

    private long allocate(VkMemoryRequirements requirements) throws ChaosVkException {
        int type = this.device.memoryType(requirements.memoryTypeBits(), VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
        if (type < 0) {
            throw new ChaosVkException("no device-local memory");
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkMemoryAllocateInfo allocation = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .allocationSize(requirements.size())
                    .memoryTypeIndex(type);
            long[] memory = new long[1];
            ChaosVkDevice.check(vkAllocateMemory(this.device.device, allocation, null, memory), "vkAllocateMemory");
            return memory[0];
        }
    }

    long emptyImageView() {
        if (!this.emptyImageCleared) {
            this.emptyImageCleared = true;
            VkCommandBuffer commands = this.queue.commands();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack)
                        .sType$Default()
                        .srcAccessMask(0)
                        .dstAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT)
                        .oldLayout(VK_IMAGE_LAYOUT_UNDEFINED)
                        .newLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                        .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                        .dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                        .image(this.emptyImage);
                colorRange(barrier.subresourceRange());
                vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT, 0,
                        null, null, barrier);
                VkImageSubresourceRange range = colorRange(VkImageSubresourceRange.calloc(stack));
                vkCmdClearColorImage(commands, this.emptyImage, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
                        VkClearColorValue.calloc(stack), range);
                barrier.srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT)
                        .dstAccessMask(VK_ACCESS_SHADER_READ_BIT)
                        .oldLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                        .newLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
                vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
                        0, null, null, barrier);
            }
        }
        return this.emptyView;
    }

    long sampler(ChaosGpuSampler state) throws ChaosVkException {
        Long cached = this.samplers.get(state);
        if (cached != null) {
            return cached;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int wrap = state.wrap() == ChaosGpuSampler.Wrap.REPEAT ? VK_SAMPLER_ADDRESS_MODE_REPEAT
                    : VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
            boolean linear = state.minFilter() == ChaosGpuSampler.Filter.LINEAR;
            VkSamplerCreateInfo info = VkSamplerCreateInfo.calloc(stack)
                    .sType$Default()
                    .magFilter(state.magFilter() == ChaosGpuSampler.Filter.LINEAR ? VK_FILTER_LINEAR
                            : VK_FILTER_NEAREST)
                    .minFilter(linear ? VK_FILTER_LINEAR : VK_FILTER_NEAREST)
                    .mipmapMode(linear ? VK_SAMPLER_MIPMAP_MODE_LINEAR : VK_SAMPLER_MIPMAP_MODE_NEAREST)
                    .addressModeU(wrap)
                    .addressModeV(wrap)
                    .addressModeW(wrap)
                    .compareEnable(state.compareLessEqual())
                    .compareOp(VK_COMPARE_OP_LESS_OR_EQUAL)
                    .maxLod(state.mipmap() ? VK_LOD_CLAMP_NONE : 0.0f);
            long[] handle = new long[1];
            ChaosVkDevice.check(vkCreateSampler(this.device.device, info, null, handle), "vkCreateSampler");
            this.samplers.put(state, handle[0]);
            return handle[0];
        }
    }

    long texelView(ChaosVkSharedBuffer buffer, ChaosGpuTextureBufferFormat format) {
        Map<ChaosGpuTextureBufferFormat, Long> views = this.texelViews.computeIfAbsent(buffer, key -> new HashMap<>());
        Long cached = views.get(format);
        if (cached != null) {
            return cached;
        }
        int elementBytes = elementBytes(format);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferViewCreateInfo info = VkBufferViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .buffer(buffer.buffer)
                    .format(vulkanFormat(format))
                    .offset(0L)
                    .range(buffer.size / elementBytes * elementBytes);
            long[] view = new long[1];
            long handle = vkCreateBufferView(this.device.device, info, null, view) == VK_SUCCESS ? view[0] : 0L;
            views.put(format, handle);
            return handle;
        }
    }

    List<Long> detach(ChaosVkSharedBuffer buffer) {
        Map<ChaosGpuTextureBufferFormat, Long> views = this.texelViews.remove(buffer);
        List<Long> handles = new ArrayList<>();
        if (views != null) {
            for (long view : views.values()) {
                if (view != 0L) {
                    handles.add(view);
                }
            }
        }
        return handles;
    }

    void destroyView(long view) {
        vkDestroyBufferView(this.device.device, view, null);
    }

    private static VkImageSubresourceRange colorRange(VkImageSubresourceRange range) {
        return range.aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).baseMipLevel(0).levelCount(1).baseArrayLayer(0)
                .layerCount(1);
    }

    private static int vulkanFormat(ChaosGpuTextureBufferFormat format) {
        return switch (format) {
            case R8I -> VK_FORMAT_R8_SINT;
            case R32I -> VK_FORMAT_R32_SINT;
            case R32F -> VK_FORMAT_R32_SFLOAT;
            case RGBA8 -> VK_FORMAT_R8G8B8A8_UNORM;
            case RGBA32I -> VK_FORMAT_R32G32B32A32_SINT;
            case RGBA32F -> VK_FORMAT_R32G32B32A32_SFLOAT;
        };
    }

    private static int elementBytes(ChaosGpuTextureBufferFormat format) {
        return switch (format) {
            case R8I -> 1;
            case R32I, R32F, RGBA8 -> 4;
            case RGBA32I, RGBA32F -> 16;
        };
    }

    @Override
    public void close() {
        for (Map<ChaosGpuTextureBufferFormat, Long> views : this.texelViews.values()) {
            for (long view : views.values()) {
                if (view != 0L) {
                    destroyView(view);
                }
            }
        }
        this.texelViews.clear();
        this.samplers.values().forEach(handle -> vkDestroySampler(this.device.device, handle, null));
        this.samplers.clear();
        vkDestroySampler(this.device.device, this.sampler, null);
        vkDestroyImageView(this.device.device, this.emptyView, null);
        vkDestroyImage(this.device.device, this.emptyImage, null);
        vkFreeMemory(this.device.device, this.emptyImageMemory, null);
        vkDestroyBuffer(this.device.device, this.emptyStorage, null);
        vkFreeMemory(this.device.device, this.emptyStorageMemory, null);
    }
}

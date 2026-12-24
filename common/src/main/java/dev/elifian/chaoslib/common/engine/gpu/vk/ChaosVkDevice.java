//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.backend.vulkan.Destroyable;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.backend.vulkan.init.VulkanFeature;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAttributeType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDiskCache;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexAttribute;
import dev.elifian.chaoslib.core.mixin.vk.FrontendGpuDeviceAccessor;
import dev.elifian.chaoslib.core.mixin.vk.VulkanCommandEncoderAccessor;
import dev.elifian.chaoslib.core.mixin.vk.VulkanDeviceAccessor;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.LongBuffer;
import java.util.HexFormat;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkImageMemoryBarrier2;
import org.lwjgl.vulkan.VkMemoryBarrier2;
import org.lwjgl.vulkan.VkPhysicalDeviceLimits;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties2;
import org.lwjgl.vulkan.VkPhysicalDevicePushDescriptorPropertiesKHR;
import org.lwjgl.vulkan.VkPipelineCacheCreateInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ChaosVkDevice {
    static final FeatureSet GEOMETRY = features("ChaosLib geometry shaders", "geometryShader");
    static final FeatureSet TESSELLATION = features("ChaosLib tessellation", "tessellationShader");
    static final FeatureSet SHADER_STORES = features("ChaosLib shader stores", "fragmentStoresAndAtomics", "vertexPipelineStoresAndAtomics");
    static final FeatureSet UNFORMATTED_IMAGES = features("ChaosLib unformatted images", "shaderStorageImageReadWithoutFormat", "shaderStorageImageWriteWithoutFormat");
    static final FeatureSet INDEPENDENT_BLEND = features("ChaosLib independent blend", "independentBlend");
    public static final Set<FeatureSet> OPTIONAL_FEATURES = Set.of(GEOMETRY, TESSELLATION, SHADER_STORES, UNFORMATTED_IMAGES, INDEPENDENT_BLEND);

    static final long STAGE_DRAW_INDIRECT = KHRSynchronization2.VK_PIPELINE_STAGE_2_DRAW_INDIRECT_BIT_KHR;
    static final long STAGE_VERTEX_INPUT = KHRSynchronization2.VK_PIPELINE_STAGE_2_VERTEX_INPUT_BIT_KHR;
    static final long STAGE_VERTEX = KHRSynchronization2.VK_PIPELINE_STAGE_2_VERTEX_SHADER_BIT_KHR;
    static final long STAGE_TESS_CONTROL = KHRSynchronization2.VK_PIPELINE_STAGE_2_TESSELLATION_CONTROL_SHADER_BIT_KHR;
    static final long STAGE_TESS_EVALUATION = KHRSynchronization2.VK_PIPELINE_STAGE_2_TESSELLATION_EVALUATION_SHADER_BIT_KHR;
    static final long STAGE_GEOMETRY = KHRSynchronization2.VK_PIPELINE_STAGE_2_GEOMETRY_SHADER_BIT_KHR;
    static final long STAGE_FRAGMENT = KHRSynchronization2.VK_PIPELINE_STAGE_2_FRAGMENT_SHADER_BIT_KHR;
    static final long STAGE_FRAGMENT_TESTS = KHRSynchronization2.VK_PIPELINE_STAGE_2_EARLY_FRAGMENT_TESTS_BIT_KHR | KHRSynchronization2.VK_PIPELINE_STAGE_2_LATE_FRAGMENT_TESTS_BIT_KHR;
    static final long STAGE_COLOR_OUTPUT = KHRSynchronization2.VK_PIPELINE_STAGE_2_COLOR_ATTACHMENT_OUTPUT_BIT_KHR;
    static final long STAGE_COMPUTE = KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR;
    static final long STAGE_TRANSFER = KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_TRANSFER_BIT_KHR;
    static final long STAGE_HOST = KHRSynchronization2.VK_PIPELINE_STAGE_2_HOST_BIT_KHR;
    static final long STAGE_ALL_COMMANDS = KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR;
    static final long ACCESS_INDIRECT_READ = KHRSynchronization2.VK_ACCESS_2_INDIRECT_COMMAND_READ_BIT_KHR;
    static final long ACCESS_INDEX_READ = KHRSynchronization2.VK_ACCESS_2_INDEX_READ_BIT_KHR;
    static final long ACCESS_VERTEX_READ = KHRSynchronization2.VK_ACCESS_2_VERTEX_ATTRIBUTE_READ_BIT_KHR;
    static final long ACCESS_UNIFORM_READ = KHRSynchronization2.VK_ACCESS_2_UNIFORM_READ_BIT_KHR;
    static final long ACCESS_SHADER_READ = KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR;
    static final long ACCESS_SHADER_WRITE = KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR;
    static final long ACCESS_COLOR_READ = KHRSynchronization2.VK_ACCESS_2_COLOR_ATTACHMENT_READ_BIT_KHR;
    static final long ACCESS_COLOR_WRITE = KHRSynchronization2.VK_ACCESS_2_COLOR_ATTACHMENT_WRITE_BIT_KHR;
    static final long ACCESS_DEPTH_READ = KHRSynchronization2.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_READ_BIT_KHR;
    static final long ACCESS_DEPTH_WRITE = KHRSynchronization2.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT_KHR;
    static final long ACCESS_TRANSFER_READ = KHRSynchronization2.VK_ACCESS_2_TRANSFER_READ_BIT_KHR;
    static final long ACCESS_TRANSFER_WRITE = KHRSynchronization2.VK_ACCESS_2_TRANSFER_WRITE_BIT_KHR;
    static final long ACCESS_HOST_READ = KHRSynchronization2.VK_ACCESS_2_HOST_READ_BIT_KHR;
    static final long ACCESS_MEMORY_READ_WRITE = KHRSynchronization2.VK_ACCESS_2_MEMORY_READ_BIT_KHR | KHRSynchronization2.VK_ACCESS_2_MEMORY_WRITE_BIT_KHR;
    static final long ATTACHMENT_WRITES = ACCESS_COLOR_WRITE | ACCESS_DEPTH_WRITE;
    private static final long SUBMIT_TIMEOUT_NANOS = 5_000_000_000L;
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/GPU");
    private static final long PIPELINE_CACHE_BYTES = 32L << 20;
    private static final long PIPELINE_CACHE_SAVE_NANOS = 30_000_000_000L;
    private static final String PIPELINE_CACHE_ENTRY = "pipeline-cache";
    private static final int PIPELINE_CACHE_HEADER_BYTES = 16 + VK10.VK_UUID_SIZE;
    private static VkDevice pipelineCacheDevice;
    private static long pipelineCacheHandle;
    private static ChaosGpuDiskCache pipelineCacheDisk;
    private static String pipelineCacheKey;
    private static byte[] pipelineCacheIdentity;
    private static long pipelineCacheSaved;
    private static PipelineCacheSeed pipelineCacheSeed = new PipelineCacheSeed(0, false);
    /** Set by pipeline creation on any thread; cleared when the cache data is written out. */
    static volatile boolean pipelineCacheDirty;

    final VulkanDevice device;
    final VkDevice vk;
    final long vma;
    final VulkanCommandEncoder encoder;
    final FeatureSet enabled;
    final String deviceName;
    final String vendorName;
    final String driverInfo;
    final long uniformAlignment;
    final long maxUniformRange;
    final long storageAlignment;
    final long texelBufferAlignment;
    final int maxImageDimension2D;
    final int maxColorAttachments;
    final int maxSamplersPerStage;
    final float timestampPeriod;
    final int timestampBits;
    final int maxPushDescriptors;
    final long pipelineCache;
    private final VulkanCommandEncoderAccessor encoderAccess;

    private ChaosVkDevice(VulkanDevice device) {
        this.device = device;
        this.vk = device.vkDevice();
        this.vma = device.vma();
        this.encoder = device.createCommandEncoder();
        this.encoderAccess = (VulkanCommandEncoderAccessor) this.encoder;
        this.enabled = ((VulkanDeviceAccessor) device).getEnabledFeatures();
        this.deviceName = device.getDeviceInfo().name();
        this.vendorName = device.getDeviceInfo().vendorName();
        this.driverInfo = device.getDeviceInfo().driverInfo();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPhysicalDevicePushDescriptorPropertiesKHR push = VkPhysicalDevicePushDescriptorPropertiesKHR.calloc(stack).sType$Default();
            VkPhysicalDeviceProperties2 properties = VkPhysicalDeviceProperties2.calloc(stack).sType$Default().pNext(push);
            VK11.vkGetPhysicalDeviceProperties2(this.vk.getPhysicalDevice(), properties);
            VkPhysicalDeviceLimits limits = properties.properties().limits();
            this.uniformAlignment = limits.minUniformBufferOffsetAlignment();
            this.maxUniformRange = Integer.toUnsignedLong(limits.maxUniformBufferRange());
            this.storageAlignment = limits.minStorageBufferOffsetAlignment();
            this.texelBufferAlignment = limits.minTexelBufferOffsetAlignment();
            this.maxImageDimension2D = limits.maxImageDimension2D();
            this.maxColorAttachments = limits.maxColorAttachments();
            this.maxSamplersPerStage = limits.maxPerStageDescriptorSamplers();
            this.timestampPeriod = limits.timestampPeriod();
            this.timestampBits = limits.timestampComputeAndGraphics() ? 64 : 0;
            this.maxPushDescriptors = push.maxPushDescriptors();
        }
        this.pipelineCache = pipelineCacheFor(this.vk);
    }

    static ChaosVkDevice current() {
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device instanceof FrontendGpuDevice frontend) {
            GpuDeviceBackend backend = ((FrontendGpuDeviceAccessor) frontend).getBackend();
            if (backend instanceof VulkanDevice vulkan) return new ChaosVkDevice(vulkan);
        }
        return null;
    }

    public static synchronized void destroyPipelineCache(VkDevice device) {
        if (device != pipelineCacheDevice) return;
        savePipelineCache();
        VK10.vkDestroyPipelineCache(device, pipelineCacheHandle, null);
        pipelineCacheDevice = null;
        pipelineCacheHandle = 0L;
    }

    /** Writes the cache data out off-thread when pipelines were created since the last save and enough time passed. */
    static synchronized void savePipelineCacheIfStale() {
        if (!pipelineCacheDirty || System.nanoTime() - pipelineCacheSaved < PIPELINE_CACHE_SAVE_NANOS) return;
        savePipelineCache();
    }

    private static void savePipelineCache() {
        if (!pipelineCacheDirty || pipelineCacheDisk == null) return;
        pipelineCacheDirty = false;
        pipelineCacheSaved = System.nanoTime();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer size = stack.mallocPointer(1);
            if (VK10.vkGetPipelineCacheData(pipelineCacheDevice, pipelineCacheHandle, size, null) != VK10.VK_SUCCESS) return;
            ByteBuffer data = MemoryUtil.memAlloc((int) size.get(0));
            try {
                int result = VK10.vkGetPipelineCacheData(pipelineCacheDevice, pipelineCacheHandle, size, data);
                if (result != VK10.VK_SUCCESS) return;
                byte[] bytes = new byte[(int) size.get(0)];
                data.get(0, bytes);
                pipelineCacheDisk.write(pipelineCacheKey, bytes);
            } finally {
                MemoryUtil.memFree(data);
            }
        }
    }

    private static synchronized long pipelineCacheFor(VkDevice device) {
        if (device == pipelineCacheDevice) return pipelineCacheHandle;
        openPipelineCacheDisk(device);
        byte[] seed = pipelineCacheDisk.read(pipelineCacheKey);
        int seedBytes = seed == null ? 0 : seed.length;
        if (seed != null && !matchesDevice(seed, pipelineCacheIdentity)) {
            pipelineCacheDisk.remove(pipelineCacheKey);
            seed = null;
        }
        // The seed lives on the heap: a saved cache reaches megabytes, far past the 64 KiB LWJGL stack.
        ByteBuffer initialData = seed == null ? null : MemoryUtil.memAlloc(seed.length).put(0, seed);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineCacheCreateInfo info = VkPipelineCacheCreateInfo.calloc(stack).sType$Default();
            info.pInitialData(initialData);
            LongBuffer handle = stack.mallocLong(1);
            int result = VK10.vkCreatePipelineCache(device, info, null, handle);
            pipelineCacheSeed = new PipelineCacheSeed(seedBytes, initialData != null && result == VK10.VK_SUCCESS);
            if (result != VK10.VK_SUCCESS && initialData != null) {
                pipelineCacheDisk.remove(pipelineCacheKey);
                info.pInitialData(null);
                result = VK10.vkCreatePipelineCache(device, info, null, handle);
            }
            if (result != VK10.VK_SUCCESS) {
                LOGGER.warn("Vulkan pipeline cache unavailable: {}", result);
                return 0L;
            }
            pipelineCacheDevice = device;
            pipelineCacheHandle = handle.get(0);
            pipelineCacheDirty = false;
            pipelineCacheSaved = System.nanoTime();
            return pipelineCacheHandle;
        } finally {
            MemoryUtil.memFree(initialData);
        }
    }

    /** The disk seed the current pipeline cache started from: its size on disk, 0 without one, and whether the driver took it. */
    public record PipelineCacheSeed(int bytes, boolean accepted) {
    }

    public static synchronized PipelineCacheSeed pipelineCacheSeed() {
        return pipelineCacheSeed;
    }

    /** Keys the disk entry by vendor, device, driver version and cache UUID, and keeps the header fields a seed must carry. */
    private static void openPipelineCacheDisk(VkDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPhysicalDeviceProperties properties = VkPhysicalDeviceProperties.malloc(stack);
            VK10.vkGetPhysicalDeviceProperties(device.getPhysicalDevice(), properties);
            ByteBuffer identity = ByteBuffer.allocate(8 + VK10.VK_UUID_SIZE).order(ByteOrder.LITTLE_ENDIAN);
            identity.putInt(properties.vendorID()).putInt(properties.deviceID());
            for (int index = 0; index < VK10.VK_UUID_SIZE; index++) identity.put(properties.pipelineCacheUUID(index));
            pipelineCacheIdentity = identity.array();
            String driver = HexFormat.of().formatHex(pipelineCacheIdentity) + "\n" + Integer.toUnsignedString(properties.driverVersion());
            pipelineCacheKey = ChaosGpuDiskCache.key(driver, PIPELINE_CACHE_ENTRY);
        }
        if (pipelineCacheDisk == null) {
            pipelineCacheDisk = new ChaosGpuDiskCache(Minecraft.getInstance().gameDirectory.toPath().resolve("cache/chaoslib/vulkan"), PIPELINE_CACHE_BYTES);
        }
    }

    /** Checks the version one header of VkPipelineCacheHeaderVersionOne against this device before a driver parses it. */
    static boolean matchesDevice(byte[] data, byte[] identity) {
        if (data.length < PIPELINE_CACHE_HEADER_BYTES) return false;
        ByteBuffer header = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int headerSize = header.getInt(0);
        if (headerSize < PIPELINE_CACHE_HEADER_BYTES || headerSize > data.length) return false;
        if (header.getInt(4) != VK10.VK_PIPELINE_CACHE_HEADER_VERSION_ONE) return false;
        for (int index = 0; index < identity.length; index++) {
            if (data[8 + index] != identity[index]) return false;
        }
        return true;
    }

    boolean has(FeatureSet features) {
        return this.enabled.contains(features);
    }

    VkCommandBuffer initCommands() {
        return this.encoderAccess.invokeObjectInitCommandBuffer();
    }

    VkCommandBuffer currentCommands() {
        return this.encoderAccess.invokeCommandBuffer();
    }

    void submitAndWait() {
        GpuFence fence = this.encoder.createFence();
        this.encoder.submit();
        if (!fence.awaitCompletion(SUBMIT_TIMEOUT_NANOS)) {
            throw new IllegalStateException("Vulkan submit did not complete in time");
        }
    }

    long submitIndex() {
        return this.encoderAccess.getCurrentSubmitIndex();
    }

    long completedSubmitIndex() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer value = stack.mallocLong(1);
            check(VK12.vkGetSemaphoreCounterValue(this.vk, this.encoderAccess.getSubmitSemaphore(), value), "read the submit semaphore");
            return value.get(0);
        }
    }

    void destroyLater(Destroyable destroyable) {
        this.encoder.queueForDestroy(destroyable);
    }

    void label(int objectType, long handle, String label) {
        this.device.instance().debug().setObjectName(this.vk, objectType, handle, () -> label);
    }

    void check(int result, String action) {
        if (result != VK10.VK_SUCCESS) throw new IllegalStateException("Vulkan failed to " + action + ": " + result);
    }

    boolean supportsOptimal(int format, int features) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkFormatProperties properties = VkFormatProperties.malloc(stack);
            VK10.vkGetPhysicalDeviceFormatProperties(this.vk.getPhysicalDevice(), format, properties);
            return (properties.optimalTilingFeatures() & features) == features;
        }
    }

    static void memoryBarrier(VkCommandBuffer commands) {
        barrier(commands, STAGE_ALL_COMMANDS, ACCESS_MEMORY_READ_WRITE, STAGE_ALL_COMMANDS, ACCESS_MEMORY_READ_WRITE);
    }

    static void barrier(VkCommandBuffer commands, long srcStages, long srcAccess, long dstStages, long dstAccess) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkMemoryBarrier2.Buffer barrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(srcStages)
                    .srcAccessMask(srcAccess)
                    .dstStageMask(dstStages)
                    .dstAccessMask(dstAccess);
            VkDependencyInfo dependency = VkDependencyInfo.calloc(stack).sType$Default().pMemoryBarriers(barrier);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(commands, dependency);
        }
    }

    static void mipBarrier(VkCommandBuffer commands, long image, int aspect, int level) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageMemoryBarrier2.Buffer barrier = VkImageMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(STAGE_TRANSFER)
                    .srcAccessMask(ACCESS_TRANSFER_WRITE)
                    .dstStageMask(STAGE_TRANSFER)
                    .dstAccessMask(ACCESS_TRANSFER_READ)
                    .oldLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                    .newLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .image(image);
            barrier.subresourceRange().set(aspect, level, 1, 0, 1);
            VkDependencyInfo dependency = VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(barrier);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(commands, dependency);
        }
    }

    static int format(ChaosGpuTextureFormat format) {
        return switch (format) {
            case R8 -> VK10.VK_FORMAT_R8_UNORM;
            case R8UI -> VK10.VK_FORMAT_R8_UINT;
            case R8I -> VK10.VK_FORMAT_R8_SINT;
            case R16 -> VK10.VK_FORMAT_R16_UNORM;
            case R16UI -> VK10.VK_FORMAT_R16_UINT;
            case R16F -> VK10.VK_FORMAT_R16_SFLOAT;
            case R32F -> VK10.VK_FORMAT_R32_SFLOAT;
            case R32UI -> VK10.VK_FORMAT_R32_UINT;
            case R32I -> VK10.VK_FORMAT_R32_SINT;
            case RG8 -> VK10.VK_FORMAT_R8G8_UNORM;
            case RG16 -> VK10.VK_FORMAT_R16G16_UNORM;
            case RG16F -> VK10.VK_FORMAT_R16G16_SFLOAT;
            case RG32F -> VK10.VK_FORMAT_R32G32_SFLOAT;
            case RGB8, RGBA8 -> VK10.VK_FORMAT_R8G8B8A8_UNORM;
            case RGB16, RGBA16 -> VK10.VK_FORMAT_R16G16B16A16_UNORM;
            case RGB16F, RGBA16F -> VK10.VK_FORMAT_R16G16B16A16_SFLOAT;
            case RGB32F, RGBA32F -> VK10.VK_FORMAT_R32G32B32A32_SFLOAT;
            case R11F_G11F_B10F -> VK10.VK_FORMAT_B10G11R11_UFLOAT_PACK32;
            case RGB10_A2 -> VK10.VK_FORMAT_A2B10G10R10_UNORM_PACK32;
            case RGBA8_SNORM -> VK10.VK_FORMAT_R8G8B8A8_SNORM;
            case RGBA8UI -> VK10.VK_FORMAT_R8G8B8A8_UINT;
            case RGBA16UI -> VK10.VK_FORMAT_R16G16B16A16_UINT;
            case RGBA32UI -> VK10.VK_FORMAT_R32G32B32A32_UINT;
            case RGBA32I -> VK10.VK_FORMAT_R32G32B32A32_SINT;
            case DEPTH24, DEPTH32F, DEPTH24_STENCIL8 -> VK10.VK_FORMAT_D32_SFLOAT;
        };
    }

    static boolean promotesAlpha(ChaosGpuTextureFormat format) {
        return format == ChaosGpuTextureFormat.RGB8 || format == ChaosGpuTextureFormat.RGB16 || format == ChaosGpuTextureFormat.RGB16F || format == ChaosGpuTextureFormat.RGB32F;
    }

    static int format(ChaosGpuTextureBufferFormat format) {
        return switch (format) {
            case R8I -> VK10.VK_FORMAT_R8_SINT;
            case R32I -> VK10.VK_FORMAT_R32_SINT;
            case R32F -> VK10.VK_FORMAT_R32_SFLOAT;
            case RGBA8 -> VK10.VK_FORMAT_R8G8B8A8_UNORM;
            case RGBA32I -> VK10.VK_FORMAT_R32G32B32A32_SINT;
            case RGBA32F -> VK10.VK_FORMAT_R32G32B32A32_SFLOAT;
        };
    }

    static int componentBytes(ChaosGpuTextureFormat format) {
        return switch (format) {
            case R8, R8UI, R8I, RG8, RGB8, RGBA8, RGBA8_SNORM, RGBA8UI -> 1;
            case R16, R16UI, R16F, RG16, RG16F, RGB16, RGB16F, RGBA16, RGBA16F, RGBA16UI -> 2;
            case R11F_G11F_B10F, RGB10_A2 -> 0;
            default -> 4;
        };
    }

    static int texelBytes(ChaosGpuTextureFormat format) {
        int component = componentBytes(format);
        return component == 0 ? 4 : component * (format.channels() == 3 ? 4 : format.channels());
    }

    static int aspect(ChaosGpuTextureFormat format) {
        return format.isDepth() ? VK10.VK_IMAGE_ASPECT_DEPTH_BIT : VK10.VK_IMAGE_ASPECT_COLOR_BIT;
    }

    static int vertexFormat(ChaosGpuVertexAttribute attribute) {
        int components = attribute.components() - 1;
        boolean integer = attribute.kind() == ChaosGpuVertexAttribute.Kind.INTEGER;
        boolean normalized = attribute.kind() == ChaosGpuVertexAttribute.Kind.NORMALIZED;
        return switch (attribute.type()) {
            case FLOAT -> pick(components, VK10.VK_FORMAT_R32_SFLOAT, VK10.VK_FORMAT_R32G32_SFLOAT, VK10.VK_FORMAT_R32G32B32_SFLOAT, VK10.VK_FORMAT_R32G32B32A32_SFLOAT);
            case BYTE -> byteFormat(components, integer, normalized);
            case UNSIGNED_BYTE -> unsignedByteFormat(components, integer, normalized);
            case SHORT -> shortFormat(components, integer, normalized);
            case UNSIGNED_SHORT -> unsignedShortFormat(components, integer, normalized);
            case SIGNED_INT -> integer ? pick(components, VK10.VK_FORMAT_R32_SINT, VK10.VK_FORMAT_R32G32_SINT, VK10.VK_FORMAT_R32G32B32_SINT, VK10.VK_FORMAT_R32G32B32A32_SINT) : unsupported(attribute);
            case UNSIGNED_INT -> integer ? pick(components, VK10.VK_FORMAT_R32_UINT, VK10.VK_FORMAT_R32G32_UINT, VK10.VK_FORMAT_R32G32B32_UINT, VK10.VK_FORMAT_R32G32B32A32_UINT) : unsupported(attribute);
        };
    }

    private static int byteFormat(int components, boolean integer, boolean normalized) {
        if (integer) {
            return pick(components, VK10.VK_FORMAT_R8_SINT, VK10.VK_FORMAT_R8G8_SINT, VK10.VK_FORMAT_R8G8B8_SINT, VK10.VK_FORMAT_R8G8B8A8_SINT);
        }
        if (normalized) {
            return pick(components, VK10.VK_FORMAT_R8_SNORM, VK10.VK_FORMAT_R8G8_SNORM, VK10.VK_FORMAT_R8G8B8_SNORM, VK10.VK_FORMAT_R8G8B8A8_SNORM);
        }
        return pick(components, VK10.VK_FORMAT_R8_SSCALED, VK10.VK_FORMAT_R8G8_SSCALED, VK10.VK_FORMAT_R8G8B8_SSCALED, VK10.VK_FORMAT_R8G8B8A8_SSCALED);
    }

    private static int unsignedByteFormat(int components, boolean integer, boolean normalized) {
        if (integer) {
            return pick(components, VK10.VK_FORMAT_R8_UINT, VK10.VK_FORMAT_R8G8_UINT, VK10.VK_FORMAT_R8G8B8_UINT, VK10.VK_FORMAT_R8G8B8A8_UINT);
        }
        if (normalized) {
            return pick(components, VK10.VK_FORMAT_R8_UNORM, VK10.VK_FORMAT_R8G8_UNORM, VK10.VK_FORMAT_R8G8B8_UNORM, VK10.VK_FORMAT_R8G8B8A8_UNORM);
        }
        return pick(components, VK10.VK_FORMAT_R8_USCALED, VK10.VK_FORMAT_R8G8_USCALED, VK10.VK_FORMAT_R8G8B8_USCALED, VK10.VK_FORMAT_R8G8B8A8_USCALED);
    }

    private static int shortFormat(int components, boolean integer, boolean normalized) {
        if (integer) {
            return pick(components, VK10.VK_FORMAT_R16_SINT, VK10.VK_FORMAT_R16G16_SINT, VK10.VK_FORMAT_R16G16B16_SINT, VK10.VK_FORMAT_R16G16B16A16_SINT);
        }
        if (normalized) {
            return pick(components, VK10.VK_FORMAT_R16_SNORM, VK10.VK_FORMAT_R16G16_SNORM, VK10.VK_FORMAT_R16G16B16_SNORM, VK10.VK_FORMAT_R16G16B16A16_SNORM);
        }
        return pick(components, VK10.VK_FORMAT_R16_SSCALED, VK10.VK_FORMAT_R16G16_SSCALED, VK10.VK_FORMAT_R16G16B16_SSCALED, VK10.VK_FORMAT_R16G16B16A16_SSCALED);
    }

    private static int unsignedShortFormat(int components, boolean integer, boolean normalized) {
        if (integer) {
            return pick(components, VK10.VK_FORMAT_R16_UINT, VK10.VK_FORMAT_R16G16_UINT, VK10.VK_FORMAT_R16G16B16_UINT, VK10.VK_FORMAT_R16G16B16A16_UINT);
        }
        if (normalized) {
            return pick(components, VK10.VK_FORMAT_R16_UNORM, VK10.VK_FORMAT_R16G16_UNORM, VK10.VK_FORMAT_R16G16B16_UNORM, VK10.VK_FORMAT_R16G16B16A16_UNORM);
        }
        return pick(components, VK10.VK_FORMAT_R16_USCALED, VK10.VK_FORMAT_R16G16_USCALED, VK10.VK_FORMAT_R16G16B16_USCALED, VK10.VK_FORMAT_R16G16B16A16_USCALED);
    }

    static int attributeBytes(ChaosGpuAttributeType type) {
        return switch (type) {
            case BYTE, UNSIGNED_BYTE -> 1;
            case SHORT, UNSIGNED_SHORT -> 2;
            case FLOAT, SIGNED_INT, UNSIGNED_INT -> 4;
        };
    }

    private static int pick(int index, int one, int two, int three, int four) {
        return switch (index) {
            case 0 -> one;
            case 1 -> two;
            case 2 -> three;
            default -> four;
        };
    }

    private static int unsupported(ChaosGpuVertexAttribute attribute) {
        throw new IllegalArgumentException("Vulkan has no float conversion for 32-bit integer attribute at location " + attribute.location());
    }

    private static FeatureSet features(String name, String... fields) {
        VulkanFeature[] features = new VulkanFeature[fields.length];
        for (int index = 0; index < fields.length; index++) {
            features[index] = new VulkanFeature(VulkanFeatureSets.VK10_FEATURES_STRUCT, fields[index]);
        }
        return new FeatureSet(name, Set.of(), Set.of(features));
    }
}

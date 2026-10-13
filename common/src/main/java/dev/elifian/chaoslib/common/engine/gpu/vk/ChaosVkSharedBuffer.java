package dev.elifian.chaoslib.common.engine.gpu.vk;

import org.lwjgl.opengl.EXTMemoryObject;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkExportMemoryAllocateInfo;
import org.lwjgl.vulkan.VkExternalMemoryBufferCreateInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryDedicatedAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;

import static org.lwjgl.vulkan.VK10.*;

final class ChaosVkSharedBuffer extends ChaosVkShared {
    private static final int USAGE = VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT
            | VK_BUFFER_USAGE_UNIFORM_TEXEL_BUFFER_BIT | VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT
            | VK_BUFFER_USAGE_TRANSFER_SRC_BIT | VK_BUFFER_USAGE_TRANSFER_DST_BIT;

    final long buffer;
    final long size;
    final int glBuffer;
    private final long memory;
    private final int glMemory;

    private ChaosVkSharedBuffer(long buffer, long memory, long size, int glMemory, int glBuffer) {
        this.buffer = buffer;
        this.memory = memory;
        this.size = size;
        this.glMemory = glMemory;
        this.glBuffer = glBuffer;
    }

    static ChaosVkSharedBuffer create(ChaosVkDevice device, long size) throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkExternalMemoryBufferCreateInfo external = VkExternalMemoryBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .handleTypes(device.externalMemoryHandleType());
            VkBufferCreateInfo info = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .pNext(external.address())
                    .size(size)
                    .usage(USAGE)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE);
            long[] buffer = new long[1];
            ChaosVkDevice.check(vkCreateBuffer(device.device, info, null, buffer), "vkCreateBuffer");

            VkMemoryRequirements requirements = VkMemoryRequirements.malloc(stack);
            vkGetBufferMemoryRequirements(device.device, buffer[0], requirements);
            int type = device.memoryType(requirements.memoryTypeBits(), VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            if (type < 0) {
                vkDestroyBuffer(device.device, buffer[0], null);
                throw new ChaosVkException("no device-local memory for a shared buffer");
            }
            VkMemoryDedicatedAllocateInfo dedicated = VkMemoryDedicatedAllocateInfo.calloc(stack)
                    .sType$Default()
                    .buffer(buffer[0]);
            VkExportMemoryAllocateInfo export = VkExportMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .pNext(dedicated.address())
                    .handleTypes(device.externalMemoryHandleType());
            VkMemoryAllocateInfo allocation = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .pNext(export.address())
                    .allocationSize(requirements.size())
                    .memoryTypeIndex(type);
            long[] memory = new long[1];
            int result = vkAllocateMemory(device.device, allocation, null, memory);
            if (result != VK_SUCCESS) {
                vkDestroyBuffer(device.device, buffer[0], null);
                throw new ChaosVkException("vkAllocateMemory failed: " + result);
            }
            vkBindBufferMemory(device.device, buffer[0], memory[0], 0L);

            int glMemory;
            try {
                glMemory = device.importMemory(memory[0], requirements.size(), true);
            } catch (ChaosVkException failure) {
                vkDestroyBuffer(device.device, buffer[0], null);
                vkFreeMemory(device.device, memory[0], null);
                throw failure;
            }
            int glBuffer = GL45C.glCreateBuffers();
            EXTMemoryObject.glNamedBufferStorageMemEXT(glBuffer, size, glMemory, 0L);
            return new ChaosVkSharedBuffer(buffer[0], memory[0], size, glMemory, glBuffer);
        }
    }

    void destroy(ChaosVkDevice device) {
        EXTMemoryObject.glDeleteMemoryObjectsEXT(this.glMemory);
        vkDestroyBuffer(device.device, this.buffer, null);
        vkFreeMemory(device.device, this.memory, null);
    }
}

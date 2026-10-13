package dev.elifian.chaoslib.common.engine.gpu.vk;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.EXTSemaphore;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkBufferMemoryBarrier;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandBufferBeginInfo;
import org.lwjgl.vulkan.VkExportSemaphoreCreateInfo;
import org.lwjgl.vulkan.VkFenceCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryBarrier;
import org.lwjgl.vulkan.VkMemoryRequirements;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;
import org.lwjgl.vulkan.VkSubmitInfo;

import static org.lwjgl.vulkan.VK10.*;

final class ChaosVkQueue implements AutoCloseable {
    private static final int INITIAL_SLOTS = 4;
    private static final int MAX_SLOTS = 32;
    private static final int UNIFORM_RING_BYTES = 64 * 1024;
    private static final int SHADER_ACCESS = VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_SHADER_WRITE_BIT
            | VK_ACCESS_UNIFORM_READ_BIT | VK_ACCESS_INDIRECT_COMMAND_READ_BIT;

    private final ChaosVkDevice device;
    private final List<Slot> slots = new ArrayList<>();
    private Slot recording;
    private int next;
    private long submissions;

    static final class Slot {
        VkCommandBuffer commands;
        long fence;
        long openGlDone;
        long vulkanDone;
        int glOpenGlDone;
        int glVulkanDone;
        long uniformBuffer;
        long uniformMemory;
        ByteBuffer uniformMapping;
        int uniformUsed;
        final List<ChaosVkSharedBuffer> buffers = new ArrayList<>();
        final List<ChaosVkSharedImage> images = new ArrayList<>();
        long sequence;
        boolean pending;
        boolean signalled;
    }

    ChaosVkQueue(ChaosVkDevice device) throws ChaosVkException {
        this.device = device;
        for (int index = 0; index < INITIAL_SLOTS; index++) {
            this.slots.add(createSlot());
        }
    }

    private Slot createSlot() throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferAllocateInfo allocate = VkCommandBufferAllocateInfo.calloc(stack)
                    .sType$Default()
                    .commandPool(this.device.commandPool)
                    .level(VK_COMMAND_BUFFER_LEVEL_PRIMARY)
                    .commandBufferCount(1);
            PointerBuffer buffers = stack.mallocPointer(1);
            ChaosVkDevice.check(vkAllocateCommandBuffers(this.device.device, allocate, buffers),
                    "vkAllocateCommandBuffers");
            Slot slot = new Slot();
            slot.commands = new VkCommandBuffer(buffers.get(0), this.device.device);
            long[] fence = new long[1];
            ChaosVkDevice.check(vkCreateFence(this.device.device, VkFenceCreateInfo.calloc(stack).sType$Default(),
                    null, fence), "vkCreateFence");
            slot.fence = fence[0];
            slot.openGlDone = exportableSemaphore();
            slot.vulkanDone = exportableSemaphore();
            slot.glOpenGlDone = this.device.importSemaphore(slot.openGlDone, EXTSemaphore.glGenSemaphoresEXT());
            slot.glVulkanDone = this.device.importSemaphore(slot.vulkanDone, EXTSemaphore.glGenSemaphoresEXT());
            createUniformRing(slot);
            return slot;
        }
    }

    private long exportableSemaphore() throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkExportSemaphoreCreateInfo export = VkExportSemaphoreCreateInfo.calloc(stack)
                    .sType$Default()
                    .handleTypes(this.device.externalSemaphoreHandleType());
            VkSemaphoreCreateInfo info = VkSemaphoreCreateInfo.calloc(stack).sType$Default().pNext(export.address());
            long[] semaphore = new long[1];
            ChaosVkDevice.check(vkCreateSemaphore(this.device.device, info, null, semaphore), "vkCreateSemaphore");
            return semaphore[0];
        }
    }

    private void createUniformRing(Slot slot) throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo info = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(UNIFORM_RING_BYTES)
                    .usage(VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE);
            long[] handle = new long[1];
            ChaosVkDevice.check(vkCreateBuffer(this.device.device, info, null, handle), "vkCreateBuffer");
            slot.uniformBuffer = handle[0];
            VkMemoryRequirements requirements = VkMemoryRequirements.malloc(stack);
            vkGetBufferMemoryRequirements(this.device.device, slot.uniformBuffer, requirements);
            int type = this.device.memoryType(requirements.memoryTypeBits(),
                    VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            if (type < 0) {
                throw new ChaosVkException("no host-visible memory for uniforms");
            }
            VkMemoryAllocateInfo allocation = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .allocationSize(requirements.size())
                    .memoryTypeIndex(type);
            ChaosVkDevice.check(vkAllocateMemory(this.device.device, allocation, null, handle), "vkAllocateMemory");
            slot.uniformMemory = handle[0];
            vkBindBufferMemory(this.device.device, slot.uniformBuffer, slot.uniformMemory, 0L);
            PointerBuffer mapping = stack.mallocPointer(1);
            ChaosVkDevice.check(vkMapMemory(this.device.device, slot.uniformMemory, 0L, UNIFORM_RING_BYTES, 0, mapping),
                    "vkMapMemory");
            slot.uniformMapping = MemoryUtil.memByteBuffer(mapping.get(0), UNIFORM_RING_BYTES);
        }
    }

    boolean isRecording() {
        return this.recording != null;
    }

    VkCommandBuffer commands() {
        if (this.recording == null) {
            begin();
        }
        return this.recording.commands;
    }

    private void begin() {
        Slot slot = freeSlot();
        if (slot.signalled) {
            awaitSlot(slot);
        }
        if (slot.pending) {
            if (vkGetFenceStatus(this.device.device, slot.fence) == VK_NOT_READY) {
                GL11.glFlush();
            }
            vkWaitForFences(this.device.device, slot.fence, true, Long.MAX_VALUE);
            vkResetFences(this.device.device, slot.fence);
            slot.pending = false;
        }
        slot.uniformUsed = 0;
        vkResetCommandBuffer(slot.commands, 0);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferBeginInfo info = VkCommandBufferBeginInfo.calloc(stack)
                    .sType$Default()
                    .flags(VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);
            vkBeginCommandBuffer(slot.commands, info);
        }
        this.recording = slot;
    }

    private Slot freeSlot() {
        int count = this.slots.size();
        for (int step = 0; step < count; step++) {
            Slot candidate = this.slots.get((this.next + step) % count);
            if (!candidate.pending || vkGetFenceStatus(this.device.device, candidate.fence) == VK_SUCCESS) {
                this.next = (this.next + step + 1) % count;
                return candidate;
            }
        }
        if (count < MAX_SLOTS) {
            try {
                Slot created = createSlot();
                this.slots.add(created);
                return created;
            } catch (ChaosVkException failure) {
                throw new IllegalStateException(failure.getMessage(), failure);
            }
        }
        Slot oldest = this.slots.get(this.next);
        this.next = (this.next + 1) % count;
        return oldest;
    }

    long uniformBuffer() {
        return this.recording.uniformBuffer;
    }

    long pushUniforms(ByteBuffer values, int bytes) {
        Slot slot = this.recording;
        long alignment = Math.max(this.device.uniformAlignment, 16L);
        int offset = (int) ((slot.uniformUsed + alignment - 1) / alignment * alignment);
        if (offset + bytes > UNIFORM_RING_BYTES) {
            return -1L;
        }
        MemoryUtil.memCopy(MemoryUtil.memAddress(values), MemoryUtil.memAddress(slot.uniformMapping) + offset, bytes);
        slot.uniformUsed = offset + bytes;
        return offset;
    }

    void acquire(ChaosVkSharedBuffer buffer) {
        Slot slot = this.recording;
        if (buffer.holder == slot) {
            return;
        }
        if (buffer.holder != null) {
            awaitThrough(buffer.holder);
        }
        buffer.holder = slot;
        slot.buffers.add(buffer);
        transfer(buffer.buffer, VK11.VK_QUEUE_FAMILY_EXTERNAL, this.device.queueFamily, 0, SHADER_ACCESS,
                VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT
                        | VK_PIPELINE_STAGE_DRAW_INDIRECT_BIT);
    }

    void acquire(ChaosVkSharedImage image) {
        Slot slot = this.recording;
        if (image.holder == slot) {
            return;
        }
        if (image.holder != null) {
            awaitThrough(image.holder);
        }
        image.holder = slot;
        slot.images.add(image);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageMemoryBarrier.Buffer barrier = imageTransfer(image, stack, VK11.VK_QUEUE_FAMILY_EXTERNAL,
                    this.device.queueFamily, 0, VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_SHADER_WRITE_BIT);
            vkCmdPipelineBarrier(slot.commands, VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,
                    VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT, 0, null, null, barrier);
        }
    }

    private static VkImageMemoryBarrier.Buffer imageTransfer(ChaosVkSharedImage image, MemoryStack stack,
                                                             int sourceFamily, int targetFamily, int sourceAccess,
                                                             int targetAccess) {
        VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack);
        imageTransfer(barrier.get(0), image, sourceFamily, targetFamily, sourceAccess, targetAccess);
        return barrier;
    }

    private static void imageTransfer(VkImageMemoryBarrier barrier, ChaosVkSharedImage image, int sourceFamily,
                                      int targetFamily, int sourceAccess, int targetAccess) {
        barrier.sType$Default()
                .srcAccessMask(sourceAccess)
                .dstAccessMask(targetAccess)
                .oldLayout(VK_IMAGE_LAYOUT_GENERAL)
                .newLayout(VK_IMAGE_LAYOUT_GENERAL)
                .srcQueueFamilyIndex(sourceFamily)
                .dstQueueFamilyIndex(targetFamily)
                .image(image.image);
        image.range(barrier.subresourceRange());
    }

    boolean isHeldByRecording(ChaosVkShared shared) {
        return shared.holder != null && shared.holder == this.recording;
    }

    void release(ChaosVkShared shared) {
        Slot holder = shared.holder;
        if (holder == null) {
            return;
        }
        if (holder == this.recording) {
            submit();
        }
        awaitThrough(holder);
    }

    private void transfer(long buffer, int sourceFamily, int targetFamily, int sourceAccess, int targetAccess,
                          int sourceStage, int targetStage) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferMemoryBarrier.Buffer barrier = VkBufferMemoryBarrier.calloc(1, stack)
                    .sType$Default()
                    .srcAccessMask(sourceAccess)
                    .dstAccessMask(targetAccess)
                    .srcQueueFamilyIndex(sourceFamily)
                    .dstQueueFamilyIndex(targetFamily)
                    .buffer(buffer)
                    .offset(0L)
                    .size(VK_WHOLE_SIZE);
            vkCmdPipelineBarrier(this.recording.commands, sourceStage, targetStage, 0, null, barrier, null);
        }
    }

    void barrier() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkMemoryBarrier.Buffer barrier = VkMemoryBarrier.calloc(1, stack)
                    .sType$Default()
                    .srcAccessMask(VK_ACCESS_SHADER_WRITE_BIT)
                    .dstAccessMask(SHADER_ACCESS);
            vkCmdPipelineBarrier(this.recording.commands, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
                    VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT | VK_PIPELINE_STAGE_DRAW_INDIRECT_BIT, 0, barrier, null, null);
        }
    }

    boolean submit() {
        Slot slot = this.recording;
        if (slot == null) {
            return false;
        }
        this.recording = null;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int count = slot.buffers.size();
            int imageCount = slot.images.size();
            IntBuffer glBuffers = stack.mallocInt(count);
            IntBuffer glTextures = stack.mallocInt(imageCount);
            IntBuffer layouts = stack.mallocInt(imageCount);
            VkImageMemoryBarrier.Buffer imageBarriers = null;
            if (imageCount > 0) {
                imageBarriers = VkImageMemoryBarrier.calloc(imageCount, stack);
                for (int index = 0; index < imageCount; index++) {
                    ChaosVkSharedImage image = slot.images.get(index);
                    imageTransfer(imageBarriers.get(index), image, this.device.queueFamily,
                            VK11.VK_QUEUE_FAMILY_EXTERNAL, VK_ACCESS_SHADER_WRITE_BIT, 0);
                    glTextures.put(index, image.glTexture);
                    layouts.put(index, EXTSemaphore.GL_LAYOUT_GENERAL_EXT);
                }
            }
            VkBufferMemoryBarrier.Buffer barriers = null;
            if (count > 0) {
                barriers = VkBufferMemoryBarrier.calloc(count, stack);
                for (int index = 0; index < count; index++) {
                    ChaosVkSharedBuffer buffer = slot.buffers.get(index);
                    barriers.get(index)
                            .sType$Default()
                            .srcAccessMask(VK_ACCESS_SHADER_WRITE_BIT)
                            .dstAccessMask(0)
                            .srcQueueFamilyIndex(this.device.queueFamily)
                            .dstQueueFamilyIndex(VK11.VK_QUEUE_FAMILY_EXTERNAL)
                            .buffer(buffer.buffer)
                            .offset(0L)
                            .size(VK_WHOLE_SIZE);
                    glBuffers.put(index, buffer.glBuffer);
                }
            }
            if (count > 0 || imageCount > 0) {
                vkCmdPipelineBarrier(slot.commands, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
                        VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, 0, null, barriers, imageBarriers);
            }
            vkEndCommandBuffer(slot.commands);
            EXTSemaphore.glSignalSemaphoreEXT(slot.glOpenGlDone, glBuffers, glTextures, layouts);
            VkSubmitInfo submit = VkSubmitInfo.calloc(stack)
                    .sType$Default()
                    .waitSemaphoreCount(1)
                    .pWaitSemaphores(stack.longs(slot.openGlDone))
                    .pWaitDstStageMask(stack.ints(VK_PIPELINE_STAGE_ALL_COMMANDS_BIT))
                    .pCommandBuffers(stack.pointers(slot.commands))
                    .pSignalSemaphores(stack.longs(slot.vulkanDone));
            int result = vkQueueSubmit(this.device.queue, submit, slot.fence);
            if (result != VK_SUCCESS) {
                throw new IllegalStateException("vkQueueSubmit failed: " + result);
            }
        }
        slot.pending = true;
        slot.signalled = true;
        slot.sequence = ++this.submissions;
        return true;
    }

    void await() {
        for (Slot slot : this.slots) {
            if (slot.signalled) {
                awaitSlot(slot);
            }
        }
    }

    private void awaitThrough(Slot target) {
        for (Slot slot : this.slots) {
            if (slot.signalled && slot.sequence <= target.sequence) {
                awaitSlot(slot);
            }
        }
    }

    private void awaitSlot(Slot slot) {
        slot.signalled = false;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer glBuffers = stack.mallocInt(slot.buffers.size());
            for (int index = 0; index < slot.buffers.size(); index++) {
                ChaosVkSharedBuffer buffer = slot.buffers.get(index);
                glBuffers.put(index, buffer.glBuffer);
                if (buffer.holder == slot) {
                    buffer.holder = null;
                }
            }
            int imageCount = slot.images.size();
            IntBuffer glTextures = stack.mallocInt(imageCount);
            IntBuffer layouts = stack.mallocInt(imageCount);
            for (int index = 0; index < imageCount; index++) {
                ChaosVkSharedImage image = slot.images.get(index);
                glTextures.put(index, image.glTexture);
                layouts.put(index, EXTSemaphore.GL_LAYOUT_GENERAL_EXT);
                if (image.holder == slot) {
                    image.holder = null;
                }
            }
            EXTSemaphore.glWaitSemaphoreEXT(slot.glVulkanDone, glBuffers, glTextures, layouts);
        }
        slot.buffers.clear();
        slot.images.clear();
    }

    @Override
    public void close() {
        submit();
        await();
        vkDeviceWaitIdle(this.device.device);
        for (Slot slot : this.slots) {
            vkDestroyFence(this.device.device, slot.fence, null);
            vkUnmapMemory(this.device.device, slot.uniformMemory);
            vkDestroyBuffer(this.device.device, slot.uniformBuffer, null);
            vkFreeMemory(this.device.device, slot.uniformMemory, null);
            EXTSemaphore.glDeleteSemaphoresEXT(slot.glOpenGlDone);
            EXTSemaphore.glDeleteSemaphoresEXT(slot.glVulkanDone);
            vkDestroySemaphore(this.device.device, slot.openGlDone, null);
            vkDestroySemaphore(this.device.device, slot.vulkanDone, null);
        }
    }
}

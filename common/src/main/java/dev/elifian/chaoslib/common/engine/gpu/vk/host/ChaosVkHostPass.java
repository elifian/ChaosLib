//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk.host;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import dev.elifian.chaoslib.core.mixin.vk.VulkanRenderPassAccessor;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.KHRDynamicRendering;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.lwjgl.vulkan.VkViewport;

public final class ChaosVkHostPass {
    private static final int MAX_VERTEX_SLOTS = 16;
    private static final int MAX_CONSTANT_BYTES = 256;
    private static final int ALL_STAGES = Integer.MAX_VALUE;

    private static final GpuBufferSlice[] VERTEX_BUFFERS = new GpuBufferSlice[MAX_VERTEX_SLOTS];
    private static final ByteBuffer CONSTANTS = MemoryUtil.memAlloc(MAX_CONSTANT_BYTES);

    private static RenderPassDescriptor descriptor;
    private static VulkanRenderPass pass;
    private static GpuBuffer indexBuffer;
    private static IndexType indexType;
    private static int scissorX;
    private static int scissorY;
    private static int scissorWidth;
    private static int scissorHeight;
    private static boolean constantsPushed;
    private static boolean suspended;
    private static Resumer pendingResume;

    private ChaosVkHostPass() {
    }

    public static void begin(RenderPassDescriptor passDescriptor, VulkanRenderPass backend) {
        descriptor = passDescriptor;
        pass = backend;
        indexBuffer = null;
        indexType = null;
        constantsPushed = false;
        suspended = false;
        pendingResume = null;
        Arrays.fill(VERTEX_BUFFERS, null);
        scissorX = passDescriptor.renderArea().x();
        scissorY = passDescriptor.renderArea().y();
        scissorWidth = passDescriptor.renderArea().width();
        scissorHeight = passDescriptor.renderArea().height();
    }

    public static void end() {
        if (pendingResume != null && !pendingResume.handOverRendering()) resumeIfPending();
        descriptor = null;
        pass = null;
        suspended = false;
        pendingResume = null;
    }

    public static boolean isOpen() {
        return pass != null;
    }

    public static boolean isSuspended() {
        return pass != null && suspended;
    }

    public static boolean isResumePending() {
        return pendingResume != null;
    }

    public static void vertexBuffer(int slot, GpuBufferSlice slice) {
        VERTEX_BUFFERS[slot] = slice;
    }

    public static void indexBuffer(GpuBuffer buffer, IndexType type) {
        indexBuffer = buffer;
        indexType = type;
    }

    public static void scissor(int x, int y, int width, int height) {
        scissorX = x;
        scissorY = y;
        scissorWidth = width;
        scissorHeight = height;
    }

    public static void constants(ByteBuffer values) {
        CONSTANTS.clear();
        CONSTANTS.put(values.duplicate()).flip();
        constantsPushed = true;
    }

    public static boolean suspend(VkCommandBuffer commands) {
        if (pass == null) return false;
        if (suspended) {
            if (pendingResume == null) return false;
            pendingResume = null;
            return true;
        }
        suspended = true;
        KHRDynamicRendering.vkCmdEndRenderingKHR(commands);
        return true;
    }

    /**
     * Ends the host's dynamic rendering if it is still recording, so ChaosGpu work can follow, and resumes it through
     * {@code resumer} when the host records next. A pass suspended by host state capture stays with its own resume.
     */
    public static void interrupt(VkCommandBuffer commands, Resumer resumer) {
        if (pass == null || suspended) return;
        suspended = true;
        pendingResume = resumer;
        KHRDynamicRendering.vkCmdEndRenderingKHR(commands);
    }

    public static void resumeLater(Resumer resumer) {
        pendingResume = resumer;
    }

    public static void resumeIfPending() {
        Resumer resumer = pendingResume;
        if (resumer != null) {
            pendingResume = null;
            resumer.resume();
        }
    }

    public static void resume(VkCommandBuffer commands) {
        if (pass == null || !suspended) return;
        suspended = false;
        beginRendering(commands);
        VulkanRenderPassAccessor access = (VulkanRenderPassAccessor) pass;
        bindState(commands, access);
        access.setAnyDescriptorDirty(true);
    }

    private static void beginRendering(VkCommandBuffer commands) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            List<RenderPassDescriptor.Attachment<Optional<Vector4fc>>> colorAttachments = descriptor.colorAttachments();
            VkRenderingAttachmentInfo.Buffer colors = VkRenderingAttachmentInfo.calloc(colorAttachments.size(), stack);
            for (int index = 0; index < colorAttachments.size(); index++) {
                RenderPassDescriptor.Attachment<Optional<Vector4fc>> attachment = colorAttachments.get(index);
                VkRenderingAttachmentInfo color = colors.get(index).sType$Default();
                if (attachment != null) {
                    VulkanGpuTextureView textureView = (VulkanGpuTextureView) attachment.textureView();
                    color.imageView(textureView.vkImageView())
                            .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                            .loadOp(VK10.VK_ATTACHMENT_LOAD_OP_LOAD)
                            .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
                } else {
                    color.loadOp(VK10.VK_ATTACHMENT_LOAD_OP_DONT_CARE).storeOp(VK10.VK_ATTACHMENT_STORE_OP_DONT_CARE);
                }
            }
            VkRenderingInfo info = VkRenderingInfo.calloc(stack)
                    .sType$Default()
                    .layerCount(1)
                    .viewMask(0)
                    .pColorAttachments(colors);
            info.renderArea().offset().set(descriptor.renderArea().x(), descriptor.renderArea().y());
            info.renderArea().extent().set(descriptor.renderArea().width(), descriptor.renderArea().height());
            RenderPassDescriptor.Attachment<OptionalDouble> depth = descriptor.depthAttachment();
            if (depth != null) {
                info.pDepthAttachment(VkRenderingAttachmentInfo.calloc(stack)
                        .sType$Default()
                        .imageView(((VulkanGpuTextureView) depth.textureView()).vkImageView())
                        .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                        .loadOp(VK10.VK_ATTACHMENT_LOAD_OP_LOAD)
                        .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE));
            }
            KHRDynamicRendering.vkCmdBeginRenderingKHR(commands, info);
        }
    }

    private static void bindState(VkCommandBuffer commands, VulkanRenderPassAccessor access) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkViewport.Buffer viewport = VkViewport.calloc(1, stack);
            viewport.x(0.0F)
                    .y(0.0F)
                    .width(access.getOutputWidth())
                    .height(access.getOutputHeight())
                    .minDepth(0.0F)
                    .maxDepth(1.0F);
            VK10.vkCmdSetViewport(commands, 0, viewport);
            VkRect2D.Buffer scissor = VkRect2D.calloc(1, stack);
            scissor.offset().set(scissorX, scissorY);
            scissor.extent().set(scissorWidth, scissorHeight);
            VK10.vkCmdSetScissor(commands, 0, scissor);
            VulkanRenderPipeline pipeline = access.getPipeline();
            if (pipeline == null) return;
            long bindPipeline = access.getHasDepth() ? pipeline.withDepthPipeline() : pipeline.withoutDepthPipeline();
            VK10.vkCmdBindPipeline(commands, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, bindPipeline);
            for (int slot = 0; slot < MAX_VERTEX_SLOTS; slot++) {
                GpuBufferSlice slice = VERTEX_BUFFERS[slot];
                if (slice != null) {
                    VK10.vkCmdBindVertexBuffers(commands, slot, stack.longs(((VulkanGpuBuffer) slice.buffer()).vkBuffer()), stack.longs(slice.offset()));
                }
            }
            if (indexBuffer != null) {
                VK10.vkCmdBindIndexBuffer(commands, ((VulkanGpuBuffer) indexBuffer).vkBuffer(), 0L, indexType == IndexType.SHORT ? VK10.VK_INDEX_TYPE_UINT16 : VK10.VK_INDEX_TYPE_UINT32);
            }
            if (constantsPushed) VK10.vkCmdPushConstants(commands, pipeline.pipelineLayout(), ALL_STAGES, 0, CONSTANTS);
        }
    }

    public interface Resumer {
        void resume();

        boolean handOverRendering();
    }
}

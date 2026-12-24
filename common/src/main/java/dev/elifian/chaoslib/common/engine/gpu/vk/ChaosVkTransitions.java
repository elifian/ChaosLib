//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAccess;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuUsage;

/**
 * Declared resource transitions as synchronization2 stage and access masks. Images stay in the GENERAL layout for
 * their whole life, so a transition never changes layout.
 */
final class ChaosVkTransitions {
    private ChaosVkTransitions() {
    }

    /**
     * Queues the barrier between the two uses on {@code executor}, scoped to the image or buffer where the resource
     * has one and global otherwise; read after read needs none.
     */
    static void require(ChaosVkExecutor executor, ChaosGpuResource resource, ChaosGpuAccess from, ChaosGpuAccess to) {
        boolean sourceWrites = from.usage().writes();
        if (!sourceWrites && !to.usage().writes()) return;
        // A read before a write only needs execution order; there is nothing to make visible.
        long srcAccess = sourceWrites ? access(from.usage(), true) : 0L;
        long srcStages = stages(from);
        long dstStages = stages(to);
        long dstAccess = access(to.usage(), false);
        switch (resource) {
            case ChaosVkTexture texture when texture.image != 0L -> executor.resourceBarriers.image(texture, srcStages, srcAccess, dstStages, dstAccess);
            case ChaosVkTexture texture when texture.source != null -> executor.resourceBarriers.buffer(texture.source.handle, srcStages, srcAccess, dstStages, dstAccess);
            case ChaosVkBuffer buffer -> executor.resourceBarriers.buffer(buffer.handle, srcStages, srcAccess, dstStages, dstAccess);
            default -> executor.requireBarrier(srcStages, srcAccess, dstStages, dstAccess);
        }
    }

    static long stages(ChaosGpuAccess access) {
        return switch (access.usage()) {
            case COLOR_ATTACHMENT -> ChaosVkDevice.STAGE_COLOR_OUTPUT;
            case DEPTH_ATTACHMENT -> ChaosVkDevice.STAGE_FRAGMENT_TESTS;
            case SAMPLED, IMAGE_READ, IMAGE_WRITE, STORAGE_READ, STORAGE_WRITE, UNIFORM -> shaderStages(access.shaderStages());
            case VERTEX, INDEX -> ChaosVkDevice.STAGE_VERTEX_INPUT;
            case INDIRECT -> ChaosVkDevice.STAGE_DRAW_INDIRECT;
            case TRANSFER_READ, TRANSFER_WRITE -> ChaosVkDevice.STAGE_TRANSFER;
        };
    }

    /** Access bits of a use; a shader write as the source of a barrier has nothing to make visible from its reads. */
    static long access(ChaosGpuUsage usage, boolean isSource) {
        return switch (usage) {
            case COLOR_ATTACHMENT -> isSource ? ChaosVkDevice.ACCESS_COLOR_WRITE : ChaosVkDevice.ACCESS_COLOR_READ | ChaosVkDevice.ACCESS_COLOR_WRITE;
            case DEPTH_ATTACHMENT -> isSource ? ChaosVkDevice.ACCESS_DEPTH_WRITE : ChaosVkDevice.ACCESS_DEPTH_READ | ChaosVkDevice.ACCESS_DEPTH_WRITE;
            case SAMPLED, IMAGE_READ, STORAGE_READ -> ChaosVkDevice.ACCESS_SHADER_READ;
            case IMAGE_WRITE, STORAGE_WRITE -> isSource ? ChaosVkDevice.ACCESS_SHADER_WRITE : ChaosVkDevice.ACCESS_SHADER_READ | ChaosVkDevice.ACCESS_SHADER_WRITE;
            case UNIFORM -> ChaosVkDevice.ACCESS_UNIFORM_READ;
            case VERTEX -> ChaosVkDevice.ACCESS_VERTEX_READ;
            case INDEX -> ChaosVkDevice.ACCESS_INDEX_READ;
            case INDIRECT -> ChaosVkDevice.ACCESS_INDIRECT_READ;
            case TRANSFER_READ -> ChaosVkDevice.ACCESS_TRANSFER_READ;
            case TRANSFER_WRITE -> ChaosVkDevice.ACCESS_TRANSFER_WRITE;
        };
    }

    private static long shaderStages(int mask) {
        long stages = 0L;
        if ((mask & ChaosGpuAccess.VERTEX_STAGE) != 0) stages |= ChaosVkDevice.STAGE_VERTEX;
        if ((mask & ChaosGpuAccess.FRAGMENT_STAGE) != 0) stages |= ChaosVkDevice.STAGE_FRAGMENT;
        if ((mask & ChaosGpuAccess.COMPUTE_STAGE) != 0) stages |= ChaosVkDevice.STAGE_COMPUTE;
        if ((mask & ChaosGpuAccess.GEOMETRY_STAGE) != 0) stages |= ChaosVkDevice.STAGE_GEOMETRY;
        if ((mask & ChaosGpuAccess.TESSELLATION_STAGE) != 0) stages |= ChaosVkDevice.STAGE_TESS_CONTROL | ChaosVkDevice.STAGE_TESS_EVALUATION;
        return stages;
    }
}

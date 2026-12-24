//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAccess;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuUsage;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;

/** Declared resource transitions as {@code glMemoryBarrier} bits. */
final class ChaosGlTransitions {
    private ChaosGlTransitions() {
    }

    /**
     * Barrier bits that make writes done as {@code from} visible to {@code to}, or 0 when GL orders the two itself.
     * Only image stores and storage buffer writes are incoherent; every other GL write is visible to later commands.
     */
    static int memoryBarrierBits(ChaosGpuAccess from, ChaosGpuAccess to, boolean isBuffer) {
        ChaosGpuUsage source = from.usage();
        if (source != ChaosGpuUsage.IMAGE_WRITE && source != ChaosGpuUsage.STORAGE_WRITE) return 0;
        return switch (to.usage()) {
            case COLOR_ATTACHMENT, DEPTH_ATTACHMENT -> GL42.GL_FRAMEBUFFER_BARRIER_BIT;
            case SAMPLED -> GL42.GL_TEXTURE_FETCH_BARRIER_BIT;
            case IMAGE_READ, IMAGE_WRITE -> GL42.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT;
            case STORAGE_READ, STORAGE_WRITE -> GL43.GL_SHADER_STORAGE_BARRIER_BIT;
            case UNIFORM -> GL42.GL_UNIFORM_BARRIER_BIT;
            case VERTEX -> GL42.GL_VERTEX_ATTRIB_ARRAY_BARRIER_BIT;
            case INDEX -> GL42.GL_ELEMENT_ARRAY_BARRIER_BIT;
            case INDIRECT -> GL42.GL_COMMAND_BARRIER_BIT;
            // Texture copies fall back to framebuffer blits when glCopyImageSubData is missing.
            case TRANSFER_READ, TRANSFER_WRITE -> isBuffer ? GL42.GL_BUFFER_UPDATE_BARRIER_BIT : GL42.GL_TEXTURE_UPDATE_BARRIER_BIT | GL42.GL_FRAMEBUFFER_BARRIER_BIT;
        };
    }

    /**
     * Whether rendering into a texture is sampled next. GL orders that by itself once the texture leaves the bound
     * framebuffer; while it stays attached, as between host batches, only {@code glTextureBarrier} does.
     */
    static boolean needsTextureBarrier(ChaosGpuAccess from, ChaosGpuAccess to) {
        ChaosGpuUsage source = from.usage();
        return (source == ChaosGpuUsage.COLOR_ATTACHMENT || source == ChaosGpuUsage.DEPTH_ATTACHMENT) && to.usage() == ChaosGpuUsage.SAMPLED;
    }
}

//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuColorAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import java.util.List;
import org.lwjgl.vulkan.VK10;

final class ChaosVkRenderTarget extends ChaosVkResource implements ChaosGpuRenderTarget {
    private static final int[] FIRST_ATTACHMENT = {0};
    private static final int[] NO_ATTACHMENTS = {};

    ChaosVkTexture[] colors;
    ChaosVkTexture depth;
    int width;
    int height;
    int[] drawBuffers;
    /** Load ops per color attachment for the next begin of rendering, or null for LOAD; consumed by that begin. */
    int[] colorLoadOps;
    /** Clear colors, four floats or integer bit patterns per color attachment, read where {@link #colorLoadOps} says CLEAR. */
    int[] clearColors;
    int depthLoadOp = VK10.VK_ATTACHMENT_LOAD_OP_LOAD;
    float clearDepth;
    /** Storage a cached descriptor target refills on every begin and hands to {@link #colorLoadOps} and {@link #clearColors}. */
    int[] passLoadOps;
    int[] passClearColors;

    /** Whether the next begin of rendering clears or discards anything, so it must happen even without a draw. */
    boolean hasPendingLoadOps() {
        return this.colorLoadOps != null || this.depthLoadOp != VK10.VK_ATTACHMENT_LOAD_OP_LOAD;
    }

    int colorLoadOp(int attachment) {
        return this.colorLoadOps == null ? VK10.VK_ATTACHMENT_LOAD_OP_LOAD : this.colorLoadOps[attachment];
    }

    /** Later begins of the same pass resume what the first one cleared. */
    void consumeLoadOps() {
        this.colorLoadOps = null;
        this.depthLoadOp = VK10.VK_ATTACHMENT_LOAD_OP_LOAD;
    }

    ChaosVkRenderTarget(ChaosVkExecutor owner, String label, ChaosVkTexture[] colors, ChaosVkTexture depth) {
        super(owner, label);
        attach(colors, depth);
    }

    void attach(ChaosVkTexture[] colors, ChaosVkTexture depth) {
        this.colors = colors;
        this.depth = depth;
        ChaosVkTexture sized = colors.length > 0 ? colors[colors.length - 1] : depth;
        this.width = sized == null ? 0 : sized.width;
        this.height = sized == null ? 0 : sized.height;
        resetDrawBuffers();
    }

    void resetDrawBuffers() {
        this.drawBuffers = this.colors.length == 0 ? NO_ATTACHMENTS : FIRST_ATTACHMENT;
    }

    ChaosVkTexture drawTexture(int location) {
        int attachment = this.drawBuffers[location];
        return attachment < 0 || attachment >= this.colors.length ? null : this.colors[attachment];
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
    public int colorAttachmentCount() {
        return this.colors.length;
    }

    @Override
    public ChaosGpuTexture colorAttachment(int index) {
        return this.colors[index];
    }

    @Override
    public ChaosGpuTexture depthAttachment() {
        return this.depth;
    }

    /** Whether this target attaches exactly these attachment views, in this order. */
    boolean attaches(List<ChaosGpuColorAttachment> colorAttachments, ChaosVkTexture depthView) {
        if (this.depth != depthView || this.colors.length != colorAttachments.size()) return false;
        for (int attachment = 0; attachment < this.colors.length; attachment++) {
            ChaosGpuColorAttachment color = colorAttachments.get(attachment);
            if (this.colors[attachment] != ChaosVkExecutor.vk(color.texture()).attachment(color.level(), color.layer())) return false;
        }
        return true;
    }

    /** A cached descriptor target lives as long as its attachments; closing one drops it from the others. */
    @Override
    void onClose() {
        for (ChaosVkTexture color : this.colors) {
            if (color != null) color.forgetPassTarget(this);
        }
        if (this.depth != null) this.depth.forgetPassTarget(this);
    }
}

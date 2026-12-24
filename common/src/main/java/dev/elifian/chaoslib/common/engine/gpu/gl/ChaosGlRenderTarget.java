//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import java.util.Arrays;

final class ChaosGlRenderTarget extends ChaosGlResource implements ChaosGpuRenderTarget {
    final ChaosGlTexture[] colors;
    final ChaosGlTexture depth;
    final int width;
    final int height;
    private int[] drawBuffers;
    /** Cache key of a render pass framebuffer; null for targets the caller owns. */
    ChaosGlFramebuffers.Key passKey;

    ChaosGlRenderTarget(ChaosGlExecutor owner, String label, int id, ChaosGlTexture[] colors, ChaosGlTexture depth, int width, int height, boolean owned) {
        super(owner, label, id, owned);
        this.colors = colors;
        this.depth = depth;
        this.width = width;
        this.height = height;
    }

    boolean replaceDrawBuffers(int[] attachments) {
        if (!this.owned) return true;
        if (Arrays.equals(this.drawBuffers, attachments)) return false;
        this.drawBuffers = attachments.clone();
        return true;
    }

    void forgetDrawBuffers() {
        this.drawBuffers = null;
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

    @Override
    void onClose() {
        for (ChaosGlTexture color : this.colors) color.renderTargets.remove(this);
        if (this.depth != null) this.depth.renderTargets.remove(this);
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.FRAMEBUFFER;
    }
}

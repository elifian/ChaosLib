//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;

final class ChaosVkRenderTarget extends ChaosVkResource implements ChaosGpuRenderTarget {
    private static final int[] FIRST_ATTACHMENT = {0};
    private static final int[] NO_ATTACHMENTS = {};

    ChaosVkTexture[] colors;
    ChaosVkTexture depth;
    int width;
    int height;
    int[] drawBuffers;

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

    @Override
    void onClose() {
    }
}

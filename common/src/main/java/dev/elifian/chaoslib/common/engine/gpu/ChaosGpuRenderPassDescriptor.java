package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;
import java.util.List;

/**
 * Attachments of a render pass begun with {@link ChaosGpuExecutor#beginRenderPass(ChaosGpuRenderPassDescriptor)}.
 * Color attachment {@code i} is fragment output location {@code i}. Every attachment has the same size at its level,
 * which is the pass's viewport. Clears run when the pass begins; discarded stores happen when it closes.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuRenderPassDescriptor(String label, List<ChaosGpuColorAttachment> colors, ChaosGpuDepthAttachment depth) {
    public ChaosGpuRenderPassDescriptor {
        colors = List.copyOf(colors);
        if (colors.isEmpty() && depth == null) throw new IllegalArgumentException("Render pass '" + label + "' has no attachments");
        if (colors.size() > ChaosGpuRenderState.MAX_ATTACHMENTS) {
            throw new IllegalArgumentException("Render pass '" + label + "' has " + colors.size() + " color attachments, the limit is " + ChaosGpuRenderState.MAX_ATTACHMENTS);
        }
        int width = -1;
        int height = -1;
        for (ChaosGpuColorAttachment color : colors) {
            int colorWidth = ChaosGpuTextureDescriptor.levelSize(color.texture().width(), color.level());
            int colorHeight = ChaosGpuTextureDescriptor.levelSize(color.texture().height(), color.level());
            if (width < 0) {
                width = colorWidth;
                height = colorHeight;
            } else if (width != colorWidth || height != colorHeight) {
                throw new IllegalArgumentException("Render pass '" + label + "' mixes attachment sizes " + width + "x" + height + " and " + colorWidth + "x" + colorHeight);
            }
        }
        if (depth != null && width >= 0) {
            int depthWidth = ChaosGpuTextureDescriptor.levelSize(depth.texture().width(), depth.level());
            int depthHeight = ChaosGpuTextureDescriptor.levelSize(depth.texture().height(), depth.level());
            if (depthWidth != width || depthHeight != height) {
                throw new IllegalArgumentException("Render pass '" + label + "' has depth " + depthWidth + "x" + depthHeight + " under color " + width + "x" + height);
            }
        }
    }

    public static ChaosGpuRenderPassDescriptor of(String label, ChaosGpuDepthAttachment depth, ChaosGpuColorAttachment... colors) {
        return new ChaosGpuRenderPassDescriptor(label, List.of(colors), depth);
    }

    public int width() {
        if (this.colors.isEmpty()) return ChaosGpuTextureDescriptor.levelSize(this.depth.texture().width(), this.depth.level());
        ChaosGpuColorAttachment first = this.colors.get(0);
        return ChaosGpuTextureDescriptor.levelSize(first.texture().width(), first.level());
    }

    public int height() {
        if (this.colors.isEmpty()) return ChaosGpuTextureDescriptor.levelSize(this.depth.texture().height(), this.depth.level());
        ChaosGpuColorAttachment first = this.colors.get(0);
        return ChaosGpuTextureDescriptor.levelSize(first.texture().height(), first.level());
    }
}

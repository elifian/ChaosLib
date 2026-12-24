//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.opengl.GL11;

final class ChaosGlTexture extends ChaosGlResource implements ChaosGpuTexture {
    int width;
    int height;
    int depth;
    int target = GL11.GL_TEXTURE_2D;
    ChaosGpuTextureFormat format;
    ChaosGlBuffer source;
    ChaosGpuTextureBufferFormat bufferFormat;
    ChaosGpuSampler appliedSampler;
    int levels = 1;
    int layers = 1;
    final List<ChaosGlRenderTarget> renderTargets = new ArrayList<>(0);
    /** A colour or depth texture of the game's main render target, which the game deletes only through {@code GlStateManager}. */
    boolean isGameTarget;

    ChaosGlTexture(ChaosGlExecutor owner, String label, int id, int width, int height, boolean owned) {
        super(owner, label, id, owned);
        this.width = width;
        this.height = height;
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
    void onClose() {
        if (this.source != null) {
            this.source.dependents.remove(this);
            this.source = null;
        }
        for (ChaosGlRenderTarget target : List.copyOf(this.renderTargets)) {
            if (target.passKey != null) this.owner.framebuffers.forget(target);
        }
        this.renderTargets.clear();
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.TEXTURE;
    }
}

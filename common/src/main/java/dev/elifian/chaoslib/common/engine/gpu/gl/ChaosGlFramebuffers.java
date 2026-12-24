//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuColorAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDepthAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPassDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.gpu.debug.ChaosGlDebug;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

/**
 * Framebuffers behind descriptor render passes, one per attachment set. Sets made of owned textures and the game's main
 * target textures are cached until one of their textures closes or the game deletes it through {@code GlStateManager};
 * a set with another host texture gets a fresh framebuffer the pass deletes on close, because a mod can delete and
 * recycle that name with raw GL calls ChaosGpu never sees.
 */
final class ChaosGlFramebuffers {
    private static final int INTS_PER_ATTACHMENT = 3;

    private final ChaosGlExecutor executor;
    private final Map<Key, ChaosGlRenderTarget> targets = new HashMap<>();
    private final Key probe = new Key(new int[1 + (ChaosGpuRenderState.MAX_ATTACHMENTS + 1) * INTS_PER_ATTACHMENT]);

    ChaosGlFramebuffers(ChaosGlExecutor executor) {
        this.executor = executor;
    }

    /** The framebuffer for the descriptor's attachments; its {@code passKey} is null when the caller must close it after the pass. */
    ChaosGlRenderTarget acquire(ChaosGpuRenderPassDescriptor descriptor) {
        List<ChaosGpuColorAttachment> colors = descriptor.colors();
        ChaosGpuDepthAttachment depth = descriptor.depth();
        ChaosGlTexture[] colorTextures = new ChaosGlTexture[colors.size()];
        boolean isCacheable = true;
        Key probe = this.probe;
        probe.length = 0;
        probe.add(colors.size());
        for (int index = 0; index < colorTextures.length; index++) {
            ChaosGpuColorAttachment color = colors.get(index);
            ChaosGlTexture texture = (ChaosGlTexture) ChaosGlExecutor.gl(color.texture());
            colorTextures[index] = texture;
            isCacheable &= texture.owned || texture.isGameTarget;
            probe.add(texture.id);
            probe.add(color.level());
            probe.add(color.layer());
        }
        ChaosGlTexture depthTexture = depth == null ? null : (ChaosGlTexture) ChaosGlExecutor.gl(depth.texture());
        if (depthTexture != null) {
            isCacheable &= depthTexture.owned || depthTexture.isGameTarget;
            probe.add(depthTexture.id);
            probe.add(depth.level());
            probe.add(depth.layer());
        }
        if (!isCacheable) return create(descriptor, colorTextures, depthTexture);
        probe.rehash();
        ChaosGlRenderTarget cached = this.targets.get(probe);
        if (cached != null) return cached;
        ChaosGlRenderTarget target = create(descriptor, colorTextures, depthTexture);
        Key key = probe.copy();
        target.passKey = key;
        for (ChaosGlTexture color : colorTextures) color.renderTargets.add(target);
        if (depthTexture != null) depthTexture.renderTargets.add(target);
        this.targets.put(key, target);
        return target;
    }

    void forget(ChaosGlRenderTarget target) {
        this.targets.remove(target.passKey);
        target.close();
    }

    /** Drops the cached framebuffers that attach the host texture {@code id}, which the game is deleting; GL can hand the name out again. */
    void forgetHostTexture(int id) {
        Iterator<ChaosGlRenderTarget> iterator = this.targets.values().iterator();
        while (iterator.hasNext()) {
            ChaosGlRenderTarget target = iterator.next();
            if (!attachesHostTexture(target, id)) continue;
            iterator.remove();
            target.close();
        }
    }

    private static boolean attachesHostTexture(ChaosGlRenderTarget target, int id) {
        for (ChaosGlTexture color : target.colors) {
            if (!color.owned && color.id == id) return true;
        }
        return target.depth != null && !target.depth.owned && target.depth.id == id;
    }

    private ChaosGlRenderTarget create(ChaosGpuRenderPassDescriptor descriptor, ChaosGlTexture[] colors, ChaosGlTexture depth) {
        String label = descriptor.label();
        int id = GL30.glGenFramebuffers();
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, id);
        List<ChaosGpuColorAttachment> colorAttachments = descriptor.colors();
        for (int index = 0; index < colors.length; index++) {
            ChaosGpuColorAttachment color = colorAttachments.get(index);
            attach(GL30.GL_COLOR_ATTACHMENT0 + index, colors[index], color.level(), color.layer());
        }
        if (depth != null) attach(ChaosGlExecutor.depthAttachment(depth), depth, descriptor.depth().level(), descriptor.depth().layer());
        if (colors.length == 0) {
            GL11.glDrawBuffer(GL11.GL_NONE);
            GL11.glReadBuffer(GL11.GL_NONE);
        } else {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer buffers = stack.mallocInt(colors.length);
                for (int index = 0; index < colors.length; index++) buffers.put(index, GL30.GL_COLOR_ATTACHMENT0 + index);
                GL20.glDrawBuffers(buffers);
            }
        }
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            GL30.glDeleteFramebuffers(id);
            throw new IllegalStateException("Render pass '" + label + "' framebuffer incomplete: 0x" + Integer.toHexString(status));
        }
        this.executor.labelObject(GL30.GL_FRAMEBUFFER, id, label);
        ChaosGlDebug.check("ChaosGlFramebuffers.create." + label);
        ChaosGlRenderTarget target = new ChaosGlRenderTarget(this.executor, label, id, colors, depth, descriptor.width(), descriptor.height(), true);
        target.replaceDrawBuffers(this.executor.sequentialAttachments(colors.length));
        return target;
    }

    private static void attach(int attachment, ChaosGlTexture texture, int level, int layer) {
        switch (texture.target) {
            case GL11.GL_TEXTURE_1D -> GL30.glFramebufferTexture1D(GL30.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_1D, texture.id, level);
            case GL13.GL_TEXTURE_CUBE_MAP -> GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, attachment, GL13.GL_TEXTURE_CUBE_MAP_POSITIVE_X + layer, texture.id, level);
            case GL30.GL_TEXTURE_2D_ARRAY, GL12.GL_TEXTURE_3D -> GL30.glFramebufferTextureLayer(GL30.GL_FRAMEBUFFER, attachment, texture.id, level, layer);
            default -> GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, texture.id, level);
        }
    }

    static final class Key {
        private final int[] values;
        private int length;
        private int hash;

        private Key(int[] values) {
            this.values = values;
        }

        private void add(int value) {
            this.values[this.length++] = value;
        }

        private void rehash() {
            int hash = 1;
            for (int index = 0; index < this.length; index++) hash = 31 * hash + this.values[index];
            this.hash = hash;
        }

        private Key copy() {
            Key key = new Key(Arrays.copyOf(this.values, this.length));
            key.length = this.length;
            key.hash = this.hash;
            return key;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Arrays.equals(this.values, 0, this.length, key.values, 0, key.length);
        }

        @Override
        public int hashCode() {
            return this.hash;
        }
    }
}

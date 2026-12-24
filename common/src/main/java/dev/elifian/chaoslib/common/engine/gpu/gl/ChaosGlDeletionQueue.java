//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

final class ChaosGlDeletionQueue {
    static final int LATENCY_FRAMES = 1;

    enum Kind {
        BUFFER,
        TEXTURE,
        VERTEX_ARRAY,
        PROGRAM,
        FRAMEBUFFER,
        QUERY,
        SAMPLER
    }

    private final IntArrayList kinds = new IntArrayList();
    private final IntArrayList ids = new IntArrayList();
    private final IntArrayList frames = new IntArrayList();
    private int frame;

    void enqueue(Kind kind, int id) {
        this.kinds.add(kind.ordinal());
        this.ids.add(id);
        this.frames.add(this.frame);
    }

    int pending() {
        return this.ids.size();
    }

    void endFrame() {
        this.frame++;
        int keep = 0;
        for (int index = 0; index < this.ids.size(); index++) {
            if (this.frame - this.frames.getInt(index) > LATENCY_FRAMES) {
                delete(this.kinds.getInt(index), this.ids.getInt(index));
            } else {
                this.kinds.set(keep, this.kinds.getInt(index));
                this.ids.set(keep, this.ids.getInt(index));
                this.frames.set(keep, this.frames.getInt(index));
                keep++;
            }
        }
        this.kinds.size(keep);
        this.ids.size(keep);
        this.frames.size(keep);
    }

    void flush() {
        for (int index = 0; index < this.ids.size(); index++) delete(this.kinds.getInt(index), this.ids.getInt(index));
        this.kinds.clear();
        this.ids.clear();
        this.frames.clear();
    }

    private static void delete(int kind, int id) {
        switch (Kind.values()[kind]) {
            case BUFFER -> GL15.glDeleteBuffers(id);
            // Host passes bind these through GlStateManager; a raw delete leaves its cache naming the id, so the next texture given that id skips its bind and uploads into whatever is bound.
            case TEXTURE -> GlStateManager._deleteTexture(id);
            case VERTEX_ARRAY -> GL30.glDeleteVertexArrays(id);
            case PROGRAM -> GL20.glDeleteProgram(id);
            case FRAMEBUFFER -> GL30.glDeleteFramebuffers(id);
            case QUERY -> GL15.glDeleteQueries(id);
            case SAMPLER -> GL33.glDeleteSamplers(id);
        }
    }
}

//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.renderer.item;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.caffeinemc.mods.sodium.api.util.ColorARGB;
import net.caffeinemc.mods.sodium.api.util.NormI8;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.caffeinemc.mods.sodium.api.vertex.format.common.EntityVertex;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.lwjgl.system.MemoryStack;

final class ChaosItemReplaySodiumSink implements ChaosItemReplaySink {
    private static final int CHUNK_VERTICES = 256;
    private static final ChaosItemReplaySodiumSink INSTANCE = new ChaosItemReplaySodiumSink();

    private VertexBufferWriter writer;
    private MemoryStack stack;
    private long base;
    private long cursor;
    private int pending;

    private ChaosItemReplaySodiumSink() {
    }

    static ChaosItemReplaySink open(VertexConsumer consumer) {
        VertexBufferWriter writer = VertexBufferWriter.tryOf(consumer, EntityVertex.FORMAT);
        if (writer == null) return null;
        INSTANCE.writer = writer;
        return INSTANCE;
    }

    static void markSpritesActive(TextureAtlasSprite[] sprites) {
        SpriteUtil spriteUtil = SpriteUtil.INSTANCE;
        for (TextureAtlasSprite sprite : sprites) spriteUtil.markSpriteActive(sprite);
    }

    @Override
    public void begin(int vertexCount) {
        stack = MemoryStack.stackPush();
        base = stack.nmalloc(Math.min(vertexCount, CHUNK_VERTICES) * EntityVertex.STRIDE);
        cursor = base;
        pending = 0;
    }

    @Override
    public void vertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        EntityVertex.write(cursor, x, y, z, ColorARGB.toABGR(argb), u, v, overlay, light, NormI8.pack(nx, ny, nz));
        cursor += EntityVertex.STRIDE;
        if (++pending == CHUNK_VERTICES) flush();
    }

    @Override
    public void end() {
        flush();
        stack.close();
        stack = null;
        writer = null;
    }

    private void flush() {
        if (pending == 0) return;
        writer.push(stack, base, pending, EntityVertex.FORMAT);
        cursor = base;
        pending = 0;
    }
}

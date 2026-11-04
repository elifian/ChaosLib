//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.mixin.render.item.MinecraftItemColorsAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@ClientOnly
final class ChaosItemReplayMesh {
    static final ChaosItemReplayMesh REJECTED = new ChaosItemReplayMesh(0, new float[0], new int[0], new int[0], new TextureAtlasSprite[0]);

    private static final int FLOATS_PER_VERTEX = 8;
    private static final int INTS_PER_VERTEX = 3;
    private static final int MAX_VERTICES = 4096;
    private static final int MAX_TINTS = 16;
    private static final int MAX_SPRITES = 16;
    private static final int TINT_MASK = 0xFF;
    private static final int BAKED_NORMAL = 0x100;

    private static final float[] UNTINTED = {1.0F, 1.0F, 1.0F, 1.0F};
    private static final float[] TINT_CHANNELS = new float[MAX_TINTS * 4];
    private static final Vector3f POSITION = new Vector3f();
    private static final Vector3f NORMAL = new Vector3f();
    private static final int[] RECORD_TINTS = new int[MAX_TINTS];
    private static final List<TextureAtlasSprite> RECORD_SPRITES = new ArrayList<>();
    private static float[] recordFloats = new float[FLOATS_PER_VERTEX * 256];
    private static int[] recordInts = new int[INTS_PER_VERTEX * 256];
    private static int recordVertices;
    private static int recordTints;

    final int vertexCount;
    private final float[] floats;
    private final int[] ints;
    private final int[] tintIndices;
    private final TextureAtlasSprite[] sprites;

    private ChaosItemReplayMesh(int vertexCount, float[] floats, int[] ints, int[] tintIndices, TextureAtlasSprite[] sprites) {
        this.vertexCount = vertexCount;
        this.floats = floats;
        this.ints = ints;
        this.tintIndices = tintIndices;
        this.sprites = sprites;
    }

    TextureAtlasSprite[] sprites() {
        return sprites;
    }

    static ChaosItemReplayMesh record(BakedModel model, ItemStack stack) {
        if (stack.hasFoil()) return REJECTED;
        recordVertices = 0;
        recordTints = 0;
        RECORD_SPRITES.clear();
        RandomSource random = RandomSource.create();
        for (Direction direction : Direction.values()) {
            random.setSeed(42L);
            if (!recordQuads(model.getQuads(null, direction, random))) return REJECTED;
        }
        random.setSeed(42L);
        if (!recordQuads(model.getQuads(null, null, random))) return REJECTED;
        float[] floats = Arrays.copyOf(recordFloats, recordVertices * FLOATS_PER_VERTEX);
        int[] ints = Arrays.copyOf(recordInts, recordVertices * INTS_PER_VERTEX);
        int[] tintIndices = Arrays.copyOf(RECORD_TINTS, recordTints);
        TextureAtlasSprite[] sprites = RECORD_SPRITES.toArray(new TextureAtlasSprite[0]);
        return new ChaosItemReplayMesh(recordVertices, floats, ints, tintIndices, sprites);
    }

    void play(ItemStack stack, PoseStack.Pose pose, int overlay, int light, ChaosItemReplaySink sink) {
        if (tintIndices.length > 0) resolveTints(stack);
        sink.begin(vertexCount);
        try {
            writeVertices(pose, overlay, light, sink);
        } finally {
            sink.end();
        }
    }

    private void writeVertices(PoseStack.Pose pose, int overlay, int light, ChaosItemReplaySink sink) {
        Matrix4f matrix = pose.pose();
        Matrix3f normalMatrix = pose.normal();
        Vector3f position = POSITION;
        Vector3f normal = NORMAL;
        float lastNx = 0.0F;
        float lastNy = 0.0F;
        float lastNz = 0.0F;
        boolean lastBaked = false;
        boolean hasNormal = false;
        int lastTint = 0;
        int lastTintedColor = 0;
        int shaded = 0;
        for (int i = 0; i < vertexCount; i++) {
            int f = i * FLOATS_PER_VERTEX;
            int n = i * INTS_PER_VERTEX;
            int flags = ints[n + 2];
            matrix.transformPosition(floats[f], floats[f + 1], floats[f + 2], position);

            float nx = floats[f + 5];
            float ny = floats[f + 6];
            float nz = floats[f + 7];
            boolean baked = (flags & BAKED_NORMAL) != 0;
            if (!hasNormal || nx != lastNx || ny != lastNy || nz != lastNz || baked != lastBaked) {
                if (baked) normalMatrix.transform(nx, ny, nz, normal);
                else pose.transformNormal(nx, ny, nz, normal);
                lastNx = nx;
                lastNy = ny;
                lastNz = nz;
                lastBaked = baked;
                hasNormal = true;
            }

            int tint = flags & TINT_MASK;
            int color = ints[n];
            if (tint != 0) {
                if (tint != lastTint || color != lastTintedColor) {
                    lastTint = tint;
                    lastTintedColor = color;
                    shaded = shade(color, TINT_CHANNELS, (tint - 1) * 4);
                }
                color = shaded;
            }
            int bakedLight = ints[n + 1];
            int vertexLight = bakedLight == 0 ? light : mergeLight(light, bakedLight);
            sink.vertex(position.x, position.y, position.z, color, floats[f + 3], floats[f + 4], overlay, vertexLight, normal.x, normal.y, normal.z);
        }
    }

    private void resolveTints(ItemStack stack) {
        ItemColors itemColors = ((MinecraftItemColorsAccessor) Minecraft.getInstance()).chaoslib$itemColors();
        for (int i = 0; i < tintIndices.length; i++) {
            int argb = itemColors.getColor(stack, tintIndices[i]);
            int o = i * 4;
            TINT_CHANNELS[o] = (float) (argb >>> 24) / 255.0F;
            TINT_CHANNELS[o + 1] = (float) (argb >> 16 & 255) / 255.0F;
            TINT_CHANNELS[o + 2] = (float) (argb >> 8 & 255) / 255.0F;
            TINT_CHANNELS[o + 3] = (float) (argb & 255) / 255.0F;
        }
    }

    private static int shade(int abgr, float[] channels, int offset) {
        float alpha = channels[offset];
        int a = (int) ((alpha * (float) (abgr >>> 24) / 255.0F) * 255);
        int r = (int) ((float) (abgr & 255) * channels[offset + 1]);
        int g = (int) ((float) (abgr >> 8 & 255) * channels[offset + 2]);
        int b = (int) ((float) (abgr >> 16 & 255) * channels[offset + 3]);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int mergeLight(int light, int bakedLight) {
        int blockLight = Math.max(light & 0xFFFF, bakedLight & 0xFFFF);
        int skyLight = Math.max(light >> 16 & 0xFFFF, bakedLight >>> 16);
        return blockLight | skyLight << 16;
    }

    private static boolean recordQuads(List<BakedQuad> quads) {
        for (int q = 0, count = quads.size(); q < count; q++) {
            if (!recordQuad(quads.get(q))) return false;
        }
        return true;
    }

    private static boolean recordQuad(BakedQuad quad) {
        int[] vertices = quad.getVertices();
        if (vertices.length != 32) return false;
        if (recordVertices + 4 > MAX_VERTICES) return false;
        int slot = 0;
        if (quad.isTinted()) {
            slot = tintSlot(quad.getTintIndex());
            if (slot == 0) return false;
        }
        if (!RECORD_SPRITES.contains(quad.getSprite())) {
            if (RECORD_SPRITES.size() == MAX_SPRITES) return false;
            RECORD_SPRITES.add(quad.getSprite());
        }
        ensureRecordCapacity(recordVertices + 4);

        Vec3i faceNormal = quad.getDirection().getNormal();
        for (int k = 0; k < 4; k++) {
            int src = k * 8;
            int f = recordVertices * FLOATS_PER_VERTEX;
            int n = recordVertices * INTS_PER_VERTEX;
            recordFloats[f] = Float.intBitsToFloat(vertices[src]);
            recordFloats[f + 1] = Float.intBitsToFloat(vertices[src + 1]);
            recordFloats[f + 2] = Float.intBitsToFloat(vertices[src + 2]);
            recordFloats[f + 3] = Float.intBitsToFloat(vertices[src + 4]);
            recordFloats[f + 4] = Float.intBitsToFloat(vertices[src + 5]);

            int packedNormal = vertices[src + 7];
            byte bakedX = (byte) packedNormal;
            byte bakedY = (byte) (packedNormal >> 8);
            byte bakedZ = (byte) (packedNormal >> 16);
            int flags = slot;
            if (bakedX != 0 || bakedY != 0 || bakedZ != 0) {
                flags |= BAKED_NORMAL;
                recordFloats[f + 5] = bakedX / 127.0F;
                recordFloats[f + 6] = bakedY / 127.0F;
                recordFloats[f + 7] = bakedZ / 127.0F;
            } else {
                recordFloats[f + 5] = (float) faceNormal.getX();
                recordFloats[f + 6] = (float) faceNormal.getY();
                recordFloats[f + 7] = (float) faceNormal.getZ();
            }

            recordInts[n] = slot == 0 ? shade(vertices[src + 3], UNTINTED, 0) : vertices[src + 3];
            recordInts[n + 1] = vertices[src + 6];
            recordInts[n + 2] = flags;
            recordVertices++;
        }
        return true;
    }

    private static int tintSlot(int tintIndex) {
        for (int i = 0; i < recordTints; i++) {
            if (RECORD_TINTS[i] == tintIndex) return i + 1;
        }
        if (recordTints == MAX_TINTS) return 0;
        RECORD_TINTS[recordTints] = tintIndex;
        return ++recordTints;
    }

    private static void ensureRecordCapacity(int vertices) {
        if (vertices * FLOATS_PER_VERTEX > recordFloats.length) {
            recordFloats = Arrays.copyOf(recordFloats, vertices * FLOATS_PER_VERTEX * 2);
            recordInts = Arrays.copyOf(recordInts, vertices * INTS_PER_VERTEX * 2);
        }
    }
}

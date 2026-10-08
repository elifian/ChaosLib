package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;

import dev.elifian.chaoslib.common.platform.ClientOnly;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

@ClientOnly
public final class ChaosGpuPoseArena {
    private static final int INITIAL_TEXEL_CAPACITY = 65536;

    private static final Map<Integer, ArrayDeque<Integer>> FREE_SLOTS = new HashMap<>();

    private static ChaosGpuBuffer buffer;
    private static ChaosGpuTexture texture;
    private static int texelCapacity;
    private static int usedTexels;

    private ChaosGpuPoseArena() {
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.isTextureBufferSupported();
    }

    public static ChaosGpuBuffer getBufferId() {
        ensureInitialized();
        return buffer;
    }

    public static ChaosGpuTexture getTextureId() {
        ensureInitialized();
        return texture;
    }

    public static int allocate(int boneCount) {
        int texels = boneCount * ChaosGpuLayout.MAT4_TEXELS;
        if (texels <= 0) {
            return -1;
        }

        ArrayDeque<Integer> freeSlots = FREE_SLOTS.get(texels);
        if (freeSlots != null && !freeSlots.isEmpty()) {
            return freeSlots.pollFirst();
        }

        if (!ensureCapacity(usedTexels + texels)) {
            return -1;
        }

        int poseBase = usedTexels;
        usedTexels += texels;
        return poseBase;
    }

    public static void free(int poseBase, int boneCount) {
        int texels = boneCount * ChaosGpuLayout.MAT4_TEXELS;
        if (poseBase < 0 || texels <= 0) {
            return;
        }

        FREE_SLOTS.computeIfAbsent(texels, ignored -> new ArrayDeque<>()).addLast(poseBase);
    }

    public static void invalidateAll() {
        if (texture != null) {
            texture.close();
            texture = null;
        }
        if (buffer != null) {
            buffer.close();
            buffer = null;
        }

        FREE_SLOTS.clear();
        texelCapacity = 0;
        usedTexels = 0;
    }

    private static boolean ensureCapacity(int requiredTexels) {
        ensureInitialized();
        if (buffer == null) {
            return false;
        }
        if (texelCapacity >= requiredTexels) {
            return true;
        }

        int grownCapacity = Math.max(requiredTexels, Math.max(INITIAL_TEXEL_CAPACITY, texelCapacity * 2));
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (usedTexels > 0) {
            gpu.barrier(ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.BUFFER_UPDATE);
        }
        gpu.resizeBuffer(buffer, (long) grownCapacity * 4 * Float.BYTES, (long) usedTexels * 4 * Float.BYTES);
        gpu.retargetTextureBuffer(texture, buffer, ChaosGpuTextureBufferFormat.RGBA32F);
        gpu.checkErrors("ChaosGpuPoseArena.ensureCapacity.retargetTextureBuffer");

        texelCapacity = grownCapacity;
        return true;
    }

    private static void ensureInitialized() {
        if (buffer != null || !isSupported()) {
            return;
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        buffer = gpu.createBuffer("ChaosGpuPoseArena", (long) INITIAL_TEXEL_CAPACITY * 4 * Float.BYTES,
                ChaosGpuBufferUsage.DYNAMIC);
        texture = gpu.createTextureBuffer("ChaosGpuPoseArena", buffer, ChaosGpuTextureBufferFormat.RGBA32F);
        texelCapacity = INITIAL_TEXEL_CAPACITY;
    }
}

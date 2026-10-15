package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.RenderUtils;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@ClientOnly
public final class ChaosEnginePoseBank implements AutoCloseable {

    private final ChaosGpuBuffer bufferId;
    private int capacityMatrices;
    private int usedMatrices;

    private final Map<PoseCacheKey, Integer> bakedPoses = new HashMap<>();

    private final Map<Integer, ArrayDeque<Integer>> freeTransientSlots = new HashMap<>();

    private record PoseCacheKey(ChaosGpuGeoMesh mesh, @Nullable String clipName, int buckets) {
    }

    public ChaosEnginePoseBank(int initialMatrixCapacity) {
        this.capacityMatrices = Math.max(256, initialMatrixCapacity);
        this.bufferId = ChaosGpu.executor().createBuffer("ChaosEnginePoseBank",
                (long) this.capacityMatrices * ChaosGpuLayout.MAT4_BYTES, ChaosGpuBufferUsage.STATIC);
    }

    public ChaosGpuBuffer getBufferId() {
        return this.bufferId;
    }

    public int bake(
            ChaosGpuGeoMesh mesh,
            BakedGeoModel model,
            @Nullable GeoAnimationData animationData,
            @Nullable String clipName,
            int buckets
    ) {
        PoseCacheKey cacheKey = new PoseCacheKey(mesh, clipName, buckets);
        Integer cached = this.bakedPoses.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        List<GeoBone> indexedBones = mesh.getIndexedBones();
        int boneCount = indexedBones.size();
        if (boneCount == 0) {
            throw new IllegalArgumentException("ChaosEngine cannot bake a mesh without bones");
        }

        GeoAnimationData.AnimationClip clip = animationData == null || clipName == null
                ? null
                : animationData.get(clipName);
        int bucketCount = clip == null ? 1 : Math.max(1, buckets);
        float clipLength = clip == null ? 0.0f : Math.max(1.0e-3f, clip.lengthSeconds());

        Map<GeoBone, Integer> boneSlots = new IdentityHashMap<>(boneCount * 2);
        for (int i = 0; i < boneCount; i++) {
            boneSlots.put(indexedBones.get(i), i);
        }

        int matrixCount = bucketCount * boneCount;
        ensureCapacity(this.usedMatrices + matrixCount);

        ByteBuffer staging = MemoryUtil.memAlloc(matrixCount * ChaosGpuLayout.MAT4_BYTES);
        try {
            Matrix4f[] baked = new Matrix4f[boneCount];
            for (int bucket = 0; bucket < bucketCount; bucket++) {
                model.resetPose();
                if (clip != null) {
                    float time = clipLength * bucket / bucketCount;
                    GeoAnimationRuntime.applyClipPose(animationData, clipName, time, model::getBone);
                }

                Arrays.fill(baked, null);
                PoseStack poseStack = new PoseStack();
                for (GeoBone root : model.topLevelBones()) {
                    bakeBone(root, poseStack, boneSlots, baked);
                }

                int bucketBase = bucket * boneCount;
                for (int bone = 0; bone < boneCount; bone++) {
                    Matrix4f matrix = baked[bone] == null ? new Matrix4f() : baked[bone];
                    matrix.get((bucketBase + bone) * ChaosGpuLayout.MAT4_BYTES, staging);
                }
            }

            model.resetPose();
            ChaosGpu.executor().writeBuffer(this.bufferId, (long) this.usedMatrices * ChaosGpuLayout.MAT4_BYTES,
                    staging);
        } finally {
            MemoryUtil.memFree(staging);
        }

        int base = this.usedMatrices;
        this.usedMatrices += matrixCount;
        this.bakedPoses.put(cacheKey, base);
        return base;
    }

    public int acquireTransientSlot(ChaosGpuGeoMesh mesh) {
        int boneCount = mesh.getIndexedBones().size();
        if (boneCount == 0) {
            throw new IllegalArgumentException("ChaosEngine cannot bake a mesh without bones");
        }

        ArrayDeque<Integer> free = this.freeTransientSlots.get(boneCount);
        if (free != null && !free.isEmpty()) {
            return free.pop();
        }

        ensureCapacity(this.usedMatrices + boneCount);
        int base = this.usedMatrices;
        this.usedMatrices += boneCount;
        return base;
    }

    public void writeTransientPose(int base, ChaosGpuGeoMesh mesh, BakedGeoModel model) {
        List<GeoBone> indexedBones = mesh.getIndexedBones();
        int boneCount = indexedBones.size();
        Map<GeoBone, Integer> boneSlots = new IdentityHashMap<>(boneCount * 2);
        for (int i = 0; i < boneCount; i++) {
            boneSlots.put(indexedBones.get(i), i);
        }

        Matrix4f[] baked = new Matrix4f[boneCount];
        PoseStack poseStack = new PoseStack();
        for (GeoBone root : model.topLevelBones()) {
            bakeBone(root, poseStack, boneSlots, baked);
        }

        ByteBuffer staging = MemoryUtil.memAlloc(boneCount * ChaosGpuLayout.MAT4_BYTES);
        try {
            for (int bone = 0; bone < boneCount; bone++) {
                Matrix4f matrix = baked[bone] == null ? new Matrix4f() : baked[bone];
                matrix.get(bone * ChaosGpuLayout.MAT4_BYTES, staging);
            }
            model.resetPose();
            ChaosGpu.executor().writeBuffer(this.bufferId, (long) base * ChaosGpuLayout.MAT4_BYTES, staging);
        } finally {
            MemoryUtil.memFree(staging);
        }
    }

    public void releaseTransientSlot(int base, int boneCount) {
        this.freeTransientSlots.computeIfAbsent(boneCount, ignored -> new ArrayDeque<>()).push(base);
    }
    private static void bakeBone(GeoBone bone, PoseStack poseStack, Map<GeoBone, Integer> boneSlots, Matrix4f[] baked) {
        poseStack.pushPose();
        RenderUtils.prepMatrixForBone(poseStack, bone);

        Integer slot = boneSlots.get(bone);
        if (slot != null) {
            baked[slot] = new Matrix4f(poseStack.last().pose());
        }

        for (GeoBone child : bone.getChildBones()) {
            bakeBone(child, poseStack, boneSlots, baked);
        }

        poseStack.popPose();
    }

    private void ensureCapacity(int requiredMatrices) {
        if (requiredMatrices <= this.capacityMatrices) {
            return;
        }

        int newCapacity = this.capacityMatrices;
        while (newCapacity < requiredMatrices) {
            newCapacity = newCapacity + (newCapacity >> 1) + 256;
        }

        ChaosGpu.executor().resizeBuffer(
                this.bufferId,
                (long) newCapacity * ChaosGpuLayout.MAT4_BYTES,
                (long) this.usedMatrices * ChaosGpuLayout.MAT4_BYTES);
        this.capacityMatrices = newCapacity;
    }

    @Override
    public void close() {
        this.bufferId.close();
        this.capacityMatrices = 0;
        this.usedMatrices = 0;
        this.bakedPoses.clear();
        this.freeTransientSlots.clear();
    }
}

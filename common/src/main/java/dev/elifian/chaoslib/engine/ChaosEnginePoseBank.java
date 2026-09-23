package dev.elifian.chaoslib.engine;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.cache.object.GeoBone;
import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.util.RenderUtils;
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

/**
 * Prebaked bone matrices for every engine model, sampled once at registration into a fixed number of phase
 * buckets and never recomputed.
 *
 * <p>This is what makes animation cost independent of instance count: a looping clip collapses into
 * {@code buckets * boneCount} matrices regardless of how many blocks or entities play it. The vertex shader
 * only indexes the bank; no per-frame animation work happens on either the CPU or the GPU.
 */
@ClientOnly
public final class ChaosEnginePoseBank implements AutoCloseable {
    private static final int FLOATS_PER_MATRIX = 16;
    private static final int BYTES_PER_MATRIX = FLOATS_PER_MATRIX * Float.BYTES;

    private final int bufferId;
    private int capacityMatrices;
    private int usedMatrices;

    /**
     * Caches baked pose offsets by mesh identity, clip name and bucket count, keyed independently of the
     * draw slot ({@code ModelKey}) that requested the bake. {@link ChaosEngineRetainedScene#clear()} wipes
     * the draw slots but keeps this bank alive for GPU allocation reuse, so without this cache every
     * clear()/re-register cycle (world switch, resource reload, chunk unload/reload) would re-bake and grow
     * the pose buffer without bound for models it has already baked.
     */
    private final Map<PoseCacheKey, Integer> bakedPoses = new HashMap<>();

    /**
     * Free-listed single-bucket slots reserved for the small, bounded set of instances actively
     * cross-fading between two clips. Unlike {@link #bakedPoses}, these are never shared by identity -
     * each transitioning instance owns one for the duration of its transition and returns it via
     * {@link #releaseTransientSlot(int, int)} once the blend finishes, so steady-state (non-transitioning)
     * population cost stays exactly what it was before this existed.
     */
    private final Map<Integer, ArrayDeque<Integer>> freeTransientSlots = new HashMap<>();

    private record PoseCacheKey(ChaosGpuGeoMesh mesh, @Nullable String clipName, int buckets) {
    }

    public ChaosEnginePoseBank(int initialMatrixCapacity) {
        this.capacityMatrices = Math.max(256, initialMatrixCapacity);
        this.bufferId = ChaosEngineGl.createStorageBuffer(
                (long) this.capacityMatrices * BYTES_PER_MATRIX, ChaosEngineGl.BufferUsage.STATIC);
    }

    /** Returns the shader storage buffer holding every baked matrix. */
    public int getBufferId() {
        return this.bufferId;
    }

    /**
     * Bakes {@code buckets} evenly spaced poses of {@code clipName} and returns the base matrix index.
     * A {@code null} clip bakes the model's rest pose into a single bucket.
     */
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

        ByteBuffer staging = MemoryUtil.memAlloc(matrixCount * BYTES_PER_MATRIX);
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
                    matrix.get((bucketBase + bone) * BYTES_PER_MATRIX, staging);
                }
            }

            model.resetPose();
            ChaosEngineGl.uploadStorageRange(this.bufferId, (long) this.usedMatrices * BYTES_PER_MATRIX, staging);
        } finally {
            MemoryUtil.memFree(staging);
        }

        int base = this.usedMatrices;
        this.usedMatrices += matrixCount;
        this.bakedPoses.put(cacheKey, base);
        return base;
    }


    /**
     * Reserves a single-bucket slot sized for {@code mesh}'s bone count, for an instance actively
     * cross-fading between two clips. Reuses a freed slot of matching bone count when one exists;
     * otherwise grows the buffer exactly like {@link #bake(ChaosGpuGeoMesh, BakedGeoModel, GeoAnimationData,
     * String, int)} does. Pair with {@link #releaseTransientSlot(int, int)} once the blend finishes.
     */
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

    /**
     * Bakes {@code model}'s current bone pose (already mutated by the caller, e.g. via
     * {@link GeoAnimationRuntime#applyBlendedClipPose}) into a transient slot acquired via
     * {@link #acquireTransientSlot(ChaosGpuGeoMesh)}.
     */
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

        ByteBuffer staging = MemoryUtil.memAlloc(boneCount * BYTES_PER_MATRIX);
        try {
            for (int bone = 0; bone < boneCount; bone++) {
                Matrix4f matrix = baked[bone] == null ? new Matrix4f() : baked[bone];
                matrix.get(bone * BYTES_PER_MATRIX, staging);
            }
            model.resetPose();
            ChaosEngineGl.uploadStorageRange(this.bufferId, (long) base * BYTES_PER_MATRIX, staging);
        } finally {
            MemoryUtil.memFree(staging);
        }
    }

    /** Returns a transient slot to the free-list for reuse by another transitioning instance. */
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

        ChaosEngineGl.growStorageBuffer(
                this.bufferId,
                (long) newCapacity * BYTES_PER_MATRIX,
                (long) this.usedMatrices * BYTES_PER_MATRIX,
                ChaosEngineGl.BufferUsage.STATIC);
        this.capacityMatrices = newCapacity;
    }

    @Override
    public void close() {
        ChaosEngineGl.deleteBuffer(this.bufferId);
        this.capacityMatrices = 0;
        this.usedMatrices = 0;
        this.bakedPoses.clear();
        this.freeTransientSlots.clear();
    }
}

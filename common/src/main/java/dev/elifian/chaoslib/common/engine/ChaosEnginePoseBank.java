package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.lwjgl.system.MemoryUtil;

/**
 * Bone poses and channel blocks on the GPU, one mat4 each. Writes land in a CPU mirror and mark their matrices dirty;
 * {@link #flush} uploads the dirty runs, so a tick that moves thousands of channel slots costs a few uploads. Render
 * thread only.
 */
@ClientOnly
public final class ChaosEnginePoseBank implements AutoCloseable {
    /** Values one channel slot holds: a mat4 minus the stamp element. */
    public static final int CHANNELS_PER_SLOT = 15;
    private static final Matrix4fc IDENTITY = new Matrix4f();

    private final ChaosGpuBuffer bufferId;
    private int capacityMatrices;
    private int usedMatrices;
    // Mirror of every matrix ever written; the GPU copy matches it outside the dirty bits.
    private ByteBuffer mirror;
    // Upload view over the mirror, so a flush positions it instead of duplicating.
    private ByteBuffer uploadView;
    private final ChaosEngineDirtyRuns dirty;
    private final ChaosEngineDirtyRuns.Upload upload = this::upload;

    private final Map<PoseCacheKey, Integer> bakedPoses = new HashMap<>();

    private final Map<Integer, ArrayDeque<Integer>> freeTransientSlots = new HashMap<>();
    private final Map<ChaosGpuGeoMesh, PoseLayout> layouts = new IdentityHashMap<>();
    private final Quaternionf rotation = new Quaternionf();
    private Matrix4f[] boneMatrices = new Matrix4f[0];

    private record PoseCacheKey(ChaosGpuGeoMesh mesh, @Nullable String clipName, int buckets) {
    }

    private record PoseLayout(GeoBone[] bones, int[] parents, int[] slots, int slotCount) {
    }

    public ChaosEnginePoseBank(int initialMatrixCapacity) {
        this.capacityMatrices = Math.max(256, initialMatrixCapacity);
        this.bufferId = ChaosGpu.executor().createBuffer("ChaosEnginePoseBank", (long) this.capacityMatrices * ChaosGpuLayout.MAT4_BYTES, ChaosGpuBufferUsage.STATIC);
        this.mirror = MemoryUtil.memCalloc(this.capacityMatrices * ChaosGpuLayout.MAT4_BYTES).order(ByteOrder.nativeOrder());
        this.uploadView = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        this.dirty = new ChaosEngineDirtyRuns(this.capacityMatrices);
    }

    public ChaosGpuBuffer getBufferId() {
        return this.bufferId;
    }

    public int bake(ChaosGpuGeoMesh mesh, BakedGeoModel model, @Nullable GeoAnimationData animationData, @Nullable String clipName, int buckets) {
        PoseCacheKey cacheKey = new PoseCacheKey(mesh, clipName, buckets);
        Integer cached = this.bakedPoses.get(cacheKey);
        if (cached != null) return cached;

        int boneCount = mesh.getIndexedBones().size();
        if (boneCount == 0) throw new IllegalArgumentException("ChaosEngine cannot bake a mesh without bones");

        GeoAnimationData.AnimationClip clip = animationData == null || clipName == null ? null : animationData.get(clipName);
        int bucketCount = clip == null ? 1 : Math.max(1, buckets);
        float clipLength = clip == null ? 0.0f : Math.max(1.0e-3f, clip.lengthSeconds());

        PoseLayout layout = layout(mesh, model);
        int matrixCount = bucketCount * boneCount;
        ensureCapacity(this.usedMatrices + matrixCount);

        int base = this.usedMatrices;
        for (int bucket = 0; bucket < bucketCount; bucket++) {
            model.resetPose();
            if (clip != null) {
                float time = clipLength * bucket / bucketCount;
                GeoAnimationRuntime.applyClipPose(animationData, clipName, time, model.boneIndex()::get);
            }
            writePose(layout, base + bucket * boneCount);
        }
        model.resetPose();
        this.dirty.mark(base, matrixCount);

        this.usedMatrices += matrixCount;
        this.bakedPoses.put(cacheKey, base);
        return base;
    }

    public int acquireTransientSlot(ChaosGpuGeoMesh mesh) {
        int boneCount = mesh.getIndexedBones().size();
        if (boneCount == 0) throw new IllegalArgumentException("ChaosEngine cannot bake a mesh without bones");
        return acquireMatrices(boneCount);
    }

    /** One matrix for {@link #writeChannels}; free it with {@link #releaseChannelSlot}. */
    public int acquireChannelSlot() {
        return acquireMatrices(1);
    }

    /**
     * Writes a channel block read by channels.glsl: the stamp in element 0 and up to {@link #CHANNELS_PER_SLOT} values
     * after it, unused elements zeroed.
     */
    public void writeChannels(int slot, float stamp, float[] values) {
        if (values.length > CHANNELS_PER_SLOT) throw new IllegalArgumentException("At most " + CHANNELS_PER_SLOT + " channels fit one slot, got " + values.length);
        int base = slot * ChaosGpuLayout.MAT4_BYTES;
        this.mirror.putFloat(base, stamp);
        for (int i = 0; i < CHANNELS_PER_SLOT; i++) this.mirror.putFloat(base + (i + 1) * Float.BYTES, i < values.length ? values[i] : 0.0f);
        this.dirty.mark(slot, 1);
    }

    public void releaseChannelSlot(int slot) {
        releaseTransientSlot(slot, 1);
    }

    /** Consecutive matrices for poses written one by one; free them with {@link #releasePoses} and the same count. */
    public int acquirePoses(int count) {
        return acquireMatrices(count);
    }

    public void writeMatrix(int slot, Matrix4fc matrix) {
        matrix.get(slot * ChaosGpuLayout.MAT4_BYTES, this.mirror);
        this.dirty.mark(slot, 1);
    }

    public void releasePoses(int slot, int count) {
        releaseTransientSlot(slot, count);
    }

    private int acquireMatrices(int count) {
        ArrayDeque<Integer> free = this.freeTransientSlots.get(count);
        if (free != null && !free.isEmpty()) return free.pop();

        ensureCapacity(this.usedMatrices + count);
        int base = this.usedMatrices;
        this.usedMatrices += count;
        return base;
    }

    public void writeTransientPose(int base, ChaosGpuGeoMesh mesh, BakedGeoModel model) {
        PoseLayout layout = layout(mesh, model);
        writePose(layout, base);
        model.resetPose();
        this.dirty.mark(base, layout.slotCount());
    }

    /** Uploads every matrix written since the last flush, one upload per dirty run. */
    public void flush() {
        this.dirty.flush(this.upload);
    }

    private void upload(int firstMatrix, int endMatrix) {
        this.uploadView.limit(endMatrix * ChaosGpuLayout.MAT4_BYTES).position(firstMatrix * ChaosGpuLayout.MAT4_BYTES);
        ChaosGpu.executor().writeBuffer(this.bufferId, (long) firstMatrix * ChaosGpuLayout.MAT4_BYTES, this.uploadView);
    }

    public void releaseTransientSlot(int base, int boneCount) {
        this.freeTransientSlots.computeIfAbsent(boneCount, ignored -> new ArrayDeque<>()).push(base);
    }

    private PoseLayout layout(ChaosGpuGeoMesh mesh, BakedGeoModel model) {
        PoseLayout layout = this.layouts.get(mesh);
        if (layout == null) {
            layout = createLayout(mesh, model);
            this.layouts.put(mesh, layout);
            if (this.boneMatrices.length < layout.bones().length) {
                Matrix4f[] grown = new Matrix4f[layout.bones().length];
                for (int i = 0; i < grown.length; i++) {
                    grown[i] = i < this.boneMatrices.length ? this.boneMatrices[i] : new Matrix4f();
                }
                this.boneMatrices = grown;
            }
        }
        return layout;
    }

    private static PoseLayout createLayout(ChaosGpuGeoMesh mesh, BakedGeoModel model) {
        List<GeoBone> indexedBones = mesh.getIndexedBones();
        Map<GeoBone, Integer> boneSlots = new IdentityHashMap<>(indexedBones.size() * 2);
        for (int i = 0; i < indexedBones.size(); i++) boneSlots.put(indexedBones.get(i), i);

        GeoBone[] bones = model.orderedBones().toArray(new GeoBone[0]);
        Map<GeoBone, Integer> orderedIndex = new IdentityHashMap<>(bones.length * 2);
        for (int i = 0; i < bones.length; i++) orderedIndex.put(bones[i], i);
        int[] parents = new int[bones.length];
        int[] slots = new int[bones.length];
        for (int i = 0; i < bones.length; i++) {
            Integer parent = bones[i].getParent() == null ? null : orderedIndex.get(bones[i].getParent());
            parents[i] = parent == null ? -1 : parent;
            Integer slot = boneSlots.get(bones[i]);
            slots[i] = slot == null ? -1 : slot;
        }
        return new PoseLayout(bones, parents, slots, indexedBones.size());
    }

    private void writePose(PoseLayout layout, int firstMatrix) {
        ByteBuffer buffer = this.mirror;
        for (int slot = 0; slot < layout.slotCount(); slot++) {
            IDENTITY.get((firstMatrix + slot) * ChaosGpuLayout.MAT4_BYTES, buffer);
        }

        GeoBone[] bones = layout.bones();
        for (int i = 0; i < bones.length; i++) {
            int parent = layout.parents()[i];
            Matrix4f matrix = parent < 0 ? this.boneMatrices[i].identity() : this.boneMatrices[i].set(this.boneMatrices[parent]);
            applyBoneTransform(matrix, bones[i]);
            int slot = layout.slots()[i];
            if (slot >= 0) matrix.get((firstMatrix + slot) * ChaosGpuLayout.MAT4_BYTES, buffer);
        }
    }

    private void applyBoneTransform(Matrix4f matrix, GeoBone bone) {
        matrix.translate(-bone.getPosX() / 16.0f, bone.getPosY() / 16.0f, bone.getPosZ() / 16.0f);
        matrix.translate(bone.getPivotX() / 16.0f, bone.getPivotY() / 16.0f, bone.getPivotZ() / 16.0f);
        if (bone.getRotZ() != 0.0f) matrix.rotate(this.rotation.rotationZ(bone.getRotZ()));
        if (bone.getRotY() != 0.0f) matrix.rotate(this.rotation.rotationY(bone.getRotY()));
        if (bone.getRotX() != 0.0f) matrix.rotate(this.rotation.rotationX(bone.getRotX()));
        matrix.scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
        matrix.translate(-bone.getPivotX() / 16.0f, -bone.getPivotY() / 16.0f, -bone.getPivotZ() / 16.0f);
    }

    // The GPU copy keeps the used matrices; dirty ones stay marked and reach the grown buffer at the next flush.
    private void ensureCapacity(int requiredMatrices) {
        if (requiredMatrices <= this.capacityMatrices) return;

        int newCapacity = this.capacityMatrices;
        while (newCapacity < requiredMatrices) newCapacity = newCapacity + (newCapacity >> 1) + 256;

        int oldBytes = this.capacityMatrices * ChaosGpuLayout.MAT4_BYTES;
        int newBytes = newCapacity * ChaosGpuLayout.MAT4_BYTES;
        this.mirror = MemoryUtil.memRealloc(this.mirror, newBytes).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(MemoryUtil.memAddress(this.mirror) + oldBytes, 0, newBytes - oldBytes);
        this.uploadView = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        this.dirty.grow(newCapacity);
        ChaosGpu.executor().resizeBuffer(this.bufferId, (long) newBytes, (long) this.usedMatrices * ChaosGpuLayout.MAT4_BYTES);
        this.capacityMatrices = newCapacity;
    }

    @Override
    public void close() {
        this.bufferId.close();
        this.capacityMatrices = 0;
        this.usedMatrices = 0;
        this.bakedPoses.clear();
        this.freeTransientSlots.clear();
        this.layouts.clear();
        MemoryUtil.memFree(this.mirror);
        this.dirty.clear();
    }
}

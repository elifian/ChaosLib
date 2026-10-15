package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;

import dev.elifian.chaoslib.common.platform.ClientOnly;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

@ClientOnly
public final class ChaosGpuInstancedPoseBatchStorage {
    private static final Map<SourceKey, Integer> POSE_SLOTS = new HashMap<>();
    private static final Map<float[], Integer> CPU_POSE_SLOTS = new IdentityHashMap<>();
    private static Object[] uniquePoses = new Object[64];
    private static ChaosGpuStreamingTextureBuffer poses;

    private ChaosGpuInstancedPoseBatchStorage() {
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.isTextureBufferSupported();
    }

    public static void invalidateAll() {
        if (poses != null) {
            poses.close();
            poses = null;
        }
    }

    public static boolean buildLocalPoseBatch(ChaosGpuGeoMesh mesh, Object[] poseData, int count,
            int[] poseBaseOutput) {
        if (!isSupported()) {
            return false;
        }

        int floatsPerPose = mesh.getIndexedBones().size() * ChaosGpuLayout.MAT4_FLOATS;
        int texelsPerPose = mesh.getIndexedBones().size() * ChaosGpuLayout.MAT4_TEXELS;
        int uniqueCount = collectUniquePoses(poseData, count, floatsPerPose, poseBaseOutput);
        if (uniqueCount < 0) {
            return false;
        }

        if (poses == null) {
            poses = new ChaosGpuStreamingTextureBuffer("ChaosGpuInstancedPoseBatchStorage.poses",
                    ChaosGpuTextureBufferFormat.RGBA32F, 1);
        }
        int texelBase = poses.allocate(uniqueCount * texelsPerPose);
        if (texelBase < 0) {
            Arrays.fill(uniquePoses, 0, uniqueCount, null);
            return false;
        }
        try {
            long bytesPerPose = (long) floatsPerPose * Float.BYTES;
            boolean copiedAnyGpuPose = false;
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            for (int slot = 0; slot < uniqueCount; slot++) {
                Object pose = uniquePoses[slot];
                int texel = texelBase + slot * texelsPerPose;
                ChaosGpuBuffer sourceBuffer = ChaosGpuAnimationPoseStorage.bufferIdFor(pose);
                if (sourceBuffer != null) {
                    long sourceByteOffset = (long) ChaosGpuAnimationPoseStorage.poseBaseFor(pose)
                            * ChaosGpuLayout.VEC4_BYTES;
                    gpu.copyBuffer(sourceBuffer, poses.buffer(0), sourceByteOffset,
                            (long) texel * ChaosGpuLayout.VEC4_BYTES, bytesPerPose);
                    copiedAnyGpuPose = true;
                } else if (!poses.write(0, texel, (float[]) pose, floatsPerPose)) {
                    return false;
                }
            }
            if (copiedAnyGpuPose) {
                ensureWritesVisible();
            }
            if (gpu.failIfErrored("ChaosGpuInstancedPoseBatchStorage.buildLocalPoseBatch")) {
                return false;
            }
            for (int i = 0; i < count; i++) {
                poseBaseOutput[i] = texelBase + poseBaseOutput[i] * texelsPerPose;
            }
            return true;
        } finally {
            Arrays.fill(uniquePoses, 0, uniqueCount, null);
        }
    }

    public static ChaosGpuTexture getPoseTextureId() {
        return poses == null ? null : poses.texture(0);
    }

    private static int collectUniquePoses(Object[] poseData, int count, int floatsPerPose, int[] slotOutput) {
        POSE_SLOTS.clear();
        CPU_POSE_SLOTS.clear();
        int uniqueCount = 0;
        ChaosGpuBuffer lastSourceBuffer = null;
        int lastSourcePoseBase = 0;
        int lastSlot = 0;
        for (int i = 0; i < count; i++) {
            Object pose = poseData[i];
            ChaosGpuBuffer sourceBuffer = ChaosGpuAnimationPoseStorage.bufferIdFor(pose);
            if (sourceBuffer != null) {
                int sourcePoseBase = ChaosGpuAnimationPoseStorage.poseBaseFor(pose);
                if (sourceBuffer != lastSourceBuffer || sourcePoseBase != lastSourcePoseBase) {
                    SourceKey sourceKey = new SourceKey(sourceBuffer, sourcePoseBase);
                    Integer existing = POSE_SLOTS.get(sourceKey);
                    if (existing != null) {
                        lastSlot = existing;
                    } else {
                        lastSlot = uniqueCount;
                        POSE_SLOTS.put(sourceKey, lastSlot);
                        addUniquePose(uniqueCount++, pose);
                    }
                    lastSourceBuffer = sourceBuffer;
                    lastSourcePoseBase = sourcePoseBase;
                }
                slotOutput[i] = lastSlot;
                continue;
            }

            if (!(pose instanceof float[] rawPoseData) || rawPoseData.length != floatsPerPose) {
                Arrays.fill(uniquePoses, 0, uniqueCount, null);
                POSE_SLOTS.clear();
                CPU_POSE_SLOTS.clear();
                return -1;
            }
            Integer existing = CPU_POSE_SLOTS.get(rawPoseData);
            if (existing == null) {
                slotOutput[i] = uniqueCount;
                CPU_POSE_SLOTS.put(rawPoseData, uniqueCount);
                addUniquePose(uniqueCount++, pose);
            } else {
                slotOutput[i] = existing;
            }
            lastSourceBuffer = null;
        }
        POSE_SLOTS.clear();
        CPU_POSE_SLOTS.clear();
        return uniqueCount;
    }

    private static void addUniquePose(int slot, Object pose) {
        if (slot == uniquePoses.length) {
            uniquePoses = Arrays.copyOf(uniquePoses, slot << 1);
        }
        uniquePoses[slot] = pose;
    }

    private static void ensureWritesVisible() {
        if (ChaosGpu.executor().supports(ChaosGpuFeature.MEMORY_BARRIER)) {
            ChaosGpu.executor().barrier(ChaosGpuBarrier.BUFFER_UPDATE | ChaosGpuBarrier.TEXTURE_FETCH);
        }
    }

    private record SourceKey(ChaosGpuBuffer buffer, int poseBase) {
    }
}

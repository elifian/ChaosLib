package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;

@ClientOnly
public final class ChaosGpuBoneDataStorage {
    private static final ThreadLocal<UploadBuffer> BONE_UPLOAD_BUFFER = ThreadLocal.withInitial(UploadBuffer::new);
    private static final ThreadLocal<UploadBuffer> EMISSIVE_UPLOAD_BUFFER = ThreadLocal.withInitial(UploadBuffer::new);
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static ChaosGpuBuffer boneBuffer;
    private static ChaosGpuTexture boneTexture;
    private static ChaosGpuBuffer emissiveBuffer;
    private static ChaosGpuTexture emissiveTexture;
    private static long boneBufferCapacity;
    private static long emissiveBufferCapacity;
    private static float[] lastUploadedBonePoseData;
    private static float[] lastUploadedEmissiveMaskData;

    private ChaosGpuBoneDataStorage() {
    }

    public static boolean usesResolvedBoneBackend() {
        return ChaosGpuBoneResolveDispatcher.usesResolvedBackend();
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.isTextureBufferSupported();
    }

    public static boolean isInstancingSupported() {
        return ChaosGpuRuntimePolicy.isInstancingSupported();
    }

    public static void invalidateAll() {
        if (boneTexture != null) {
            boneTexture.close();
            boneTexture = null;
        }
        if (boneBuffer != null) {
            boneBuffer.close();
            boneBuffer = null;
        }
        if (emissiveTexture != null) {
            emissiveTexture.close();
            emissiveTexture = null;
        }
        if (emissiveBuffer != null) {
            emissiveBuffer.close();
            emissiveBuffer = null;
        }
        lastUploadedBonePoseData = null;
        lastUploadedEmissiveMaskData = null;
        boneBufferCapacity = 0L;
        emissiveBufferCapacity = 0L;
    }

    public static boolean bindForStandardShaders(ChaosGpuGeoMesh mesh, Object localPoseData, float[] emissiveMaskData) {
        if (!isSupported()) {
            return false;
        }

        if (!bindPoseForStandardShaders(mesh, localPoseData)) {
            return false;
        }

        uploadEmissiveMaskDataIfNeeded(emissiveMaskData);
        bindTextureToUnit(ChaosGpuLayout.UNIT_EMISSIVE_MASK, emissiveTexture);
        return true;
    }

    public static boolean bindPoseForStandardShaders(ChaosGpuGeoMesh mesh, Object localPoseData) {
        if (!isSupported()) {
            return false;
        }


        ensureInitialized();
        if (usesResolvedBoneBackend()) {
            ChaosGpuTexture resolvedTexture = ChaosGpuBoneResolveDispatcher.resolveAndBind(mesh, localPoseData);
            if (resolvedTexture == null) {
                return false;
            }
        } else {
            ChaosGpuTexture poseTexture = ChaosGpuAnimationPoseStorage.textureIdFor(localPoseData);
            if (poseTexture != null) {
                bindTextureToUnit(ChaosGpuLayout.UNIT_BONE_POSES, poseTexture);
            } else {
                if (!(localPoseData instanceof float[] rawLocalPoseData)) {
                    return false;
                }
                uploadBonePoseDataIfNeeded(rawLocalPoseData);
                bindTextureToUnit(ChaosGpuLayout.UNIT_BONE_POSES, boneTexture);
            }
        }
        return true;
    }

    public static boolean bindRawForInstancedShaders(float[] batchedLocalPoseData, float[] batchedEmissiveMaskData) {
        return bindRawForInstancedShaders(batchedLocalPoseData, batchedLocalPoseData.length, batchedEmissiveMaskData,
                batchedEmissiveMaskData.length);
    }

    public static boolean bindRawForInstancedShaders(float[] batchedLocalPoseData, int bonePoseLength,
            float[] batchedEmissiveMaskData, int emissiveMaskLength) {
        if (!isSupported()) {
            return false;
        }

        ensureInitialized();
        uploadBonePoseData(batchedLocalPoseData, bonePoseLength, false);
        uploadEmissiveMaskData(batchedEmissiveMaskData, emissiveMaskLength, false);
        bindPoseAndEmissive(boneTexture);
        return true;
    }

    public static boolean bindPoseTextureForInstancedShaders(ChaosGpuTexture poseTexture,
            float[] batchedEmissiveMaskData) {
        return bindPoseTextureForInstancedShaders(poseTexture, batchedEmissiveMaskData, batchedEmissiveMaskData.length);
    }

    public static boolean bindPoseTextureForInstancedShaders(ChaosGpuTexture poseTexture,
            float[] batchedEmissiveMaskData, int emissiveMaskLength) {
        if (!isSupported()) {
            return false;
        }

        ensureInitialized();
        uploadEmissiveMaskData(batchedEmissiveMaskData, emissiveMaskLength, false);
        bindPoseAndEmissive(poseTexture);
        return true;
    }

    public static void unbindSamplers() {
        ChaosGpu.executor().bindHost(samplerUnbindings());
        ChaosGpu.executor().checkErrors("ChaosGpuBoneDataStorage.unbindSamplers");
    }

    public static void unbindSamplers(ChaosGpuPass pass) {
        pass.bind(samplerUnbindings());
    }

    private static ChaosGpuBindings samplerUnbindings() {
        return BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES,
                null).textureBuffer(ChaosGpuLayout.UNIT_EMISSIVE_MASK, null);
    }

    private static void ensureInitialized() {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (boneBuffer == null) {
            boneBuffer = gpu.createBuffer("ChaosGpuBoneDataStorage.bone", 0L, ChaosGpuBufferUsage.DYNAMIC);
            boneTexture = gpu.createTextureBuffer("ChaosGpuBoneDataStorage.bone", boneBuffer,
                    ChaosGpuTextureBufferFormat.RGBA32F);
        }

        if (emissiveBuffer != null) {
            return;
        }

        emissiveBuffer = gpu.createBuffer("ChaosGpuBoneDataStorage.emissive", 0L, ChaosGpuBufferUsage.DYNAMIC);
        emissiveTexture = gpu.createTextureBuffer("ChaosGpuBoneDataStorage.emissive", emissiveBuffer,
                ChaosGpuTextureBufferFormat.R32F);
    }

    private static void uploadBonePoseDataIfNeeded(float[] bonePoseData) {
        if (bonePoseData == lastUploadedBonePoseData) {
            return;
        }
        uploadBonePoseData(bonePoseData, bonePoseData.length, true);
        lastUploadedBonePoseData = bonePoseData;
    }

    private static void uploadEmissiveMaskDataIfNeeded(float[] emissiveMaskData) {
        if (emissiveMaskData == lastUploadedEmissiveMaskData) {
            return;
        }
        uploadEmissiveMaskData(emissiveMaskData, emissiveMaskData.length, true);
        lastUploadedEmissiveMaskData = emissiveMaskData;
    }

    private static void uploadBonePoseData(float[] bonePoseData, int length, boolean cacheByReference) {
        FloatBuffer buffer = BONE_UPLOAD_BUFFER.get().prepare(bonePoseData, length);
        long requiredBytes = (long) length * Float.BYTES;
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (boneBufferCapacity < requiredBytes) {
            boneBufferCapacity = Math.max(requiredBytes, Math.max(1024L, boneBufferCapacity << 1));
            gpu.resizeBuffer(boneBuffer, boneBufferCapacity, 0L);
            gpu.retargetTextureBuffer(boneTexture, boneBuffer, ChaosGpuTextureBufferFormat.RGBA32F);
            ChaosGpu.executor().checkErrors("ChaosGpuBoneDataStorage.uploadBonePoseData.resize");
        }
        gpu.writeBuffer(boneBuffer, 0L, buffer);
        ChaosGpu.executor().checkErrors("ChaosGpuBoneDataStorage.uploadBonePoseData.writeBuffer");
        if (!cacheByReference) {
            lastUploadedBonePoseData = null;
        }
    }

    private static void uploadEmissiveMaskData(float[] emissiveMaskData, int length, boolean cacheByReference) {
        FloatBuffer buffer = EMISSIVE_UPLOAD_BUFFER.get().prepare(emissiveMaskData, length);
        long requiredBytes = (long) length * Float.BYTES;
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (emissiveBufferCapacity < requiredBytes) {
            emissiveBufferCapacity = Math.max(requiredBytes, Math.max(256L, emissiveBufferCapacity << 1));
            gpu.resizeBuffer(emissiveBuffer, emissiveBufferCapacity, 0L);
            gpu.retargetTextureBuffer(emissiveTexture, emissiveBuffer, ChaosGpuTextureBufferFormat.R32F);
            ChaosGpu.executor().checkErrors("ChaosGpuBoneDataStorage.uploadEmissiveMaskData.resize");
        }
        gpu.writeBuffer(emissiveBuffer, 0L, buffer);
        ChaosGpu.executor().checkErrors("ChaosGpuBoneDataStorage.uploadEmissiveMaskData.writeBuffer");
        if (!cacheByReference) {
            lastUploadedEmissiveMaskData = null;
        }
    }

    private static void bindTextureToUnit(int textureUnit, ChaosGpuTexture texture) {
        ChaosGpu.executor().bindHost(BINDINGS.clear().textureBuffer(textureUnit, texture));
        ChaosGpu.executor().checkErrors("ChaosGpuBoneDataStorage.bindTextureToUnit." + textureUnit);
    }

    private static void bindPoseAndEmissive(ChaosGpuTexture poseTexture) {
        ChaosGpu.executor().bindHost(BINDINGS.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES, poseTexture)
                .textureBuffer(ChaosGpuLayout.UNIT_EMISSIVE_MASK, emissiveTexture));
        ChaosGpu.executor().checkErrors("ChaosGpuBoneDataStorage.bindPoseAndEmissive");
    }

    private static final class UploadBuffer {
        private FloatBuffer buffer = MemoryUtil.memAllocFloat(16);

        private FloatBuffer prepare(float[] source) {
            return prepare(source, source.length);
        }

        private FloatBuffer prepare(float[] source, int length) {
            if (this.buffer.capacity() < length) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocFloat(length);
            }

            this.buffer.clear();
            this.buffer.put(source, 0, length);
            this.buffer.flip();
            return this.buffer;
        }
    }
}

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

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;

@ClientOnly
public final class ChaosGpuLightDataStorage {
    private static final ThreadLocal<IntUploadBuffer> BONE_LIGHT_UPLOAD_BUFFER =
            ThreadLocal.withInitial(IntUploadBuffer::new);
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static ChaosGpuBuffer boneLightBuffer;
    private static ChaosGpuTexture boneLightTexture;
    private static int[] lastUploadedBoneLightData;

    private ChaosGpuLightDataStorage() {
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.isTextureBufferSupported();
    }

    public static void invalidateAll() {
        if (boneLightTexture != null) {
            boneLightTexture.close();
            boneLightTexture = null;
        }
        if (boneLightBuffer != null) {
            boneLightBuffer.close();
            boneLightBuffer = null;
        }
        lastUploadedBoneLightData = null;
    }

    public static boolean bindBoneLights(int[] boneLightData) {
        return bindBoneLights(null, boneLightData, ChaosGpuLayout.UNIT_BONE_LIGHT);
    }

    public static boolean bindBoneLights(ChaosGpuPass pass, int[] boneLightData) {
        return bindBoneLights(pass, boneLightData, ChaosGpuLayout.UNIT_BONE_LIGHT);
    }

    public static boolean bindBoneLights(ChaosGpuPass pass, int[] boneLightData, int textureUnit) {
        if (!isSupported() || boneLightData == null) {
            return false;
        }

        ensureInitialized();
        uploadBoneLightsIfNeeded(boneLightData);
        apply(pass, BINDINGS.clear().textureBuffer(textureUnit, boneLightTexture));
        return true;
    }

    public static void unbindSampler() {
        apply(null, BINDINGS.clear().textureBuffer(ChaosGpuLayout.UNIT_BONE_LIGHT, null));
    }

    public static void unbindSampler(ChaosGpuPass pass) {
        unbindSampler(pass, ChaosGpuLayout.UNIT_BONE_LIGHT);
    }

    public static void unbindSampler(ChaosGpuPass pass, int textureUnit) {
        apply(pass, BINDINGS.clear().textureBuffer(textureUnit, null));
    }

    private static void apply(ChaosGpuPass pass, ChaosGpuBindings bindings) {
        if (pass == null) {
            ChaosGpu.executor().bindHost(bindings);
        } else {
            pass.bind(bindings);
        }
    }

    private static void ensureInitialized() {
        if (boneLightBuffer != null) {
            return;
        }

        boneLightBuffer = ChaosGpu.executor().createBuffer("ChaosGpuLightDataStorage.boneLight", 0L,
                ChaosGpuBufferUsage.DYNAMIC);
    }

    private static void uploadBoneLightsIfNeeded(int[] boneLightData) {
        if (boneLightData == lastUploadedBoneLightData) {
            return;
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        IntBuffer buffer = BONE_LIGHT_UPLOAD_BUFFER.get().prepare(boneLightData);
        gpu.resizeBuffer(boneLightBuffer, (long) buffer.remaining() * Integer.BYTES, 0L);
        gpu.writeBuffer(boneLightBuffer, 0L, buffer);
        if (boneLightTexture == null) {
            boneLightTexture = gpu.createTextureBuffer("ChaosGpuLightDataStorage.boneLight", boneLightBuffer,
                    ChaosGpuTextureBufferFormat.R32I);
        } else {
            gpu.retargetTextureBuffer(boneLightTexture, boneLightBuffer, ChaosGpuTextureBufferFormat.R32I);
        }
        lastUploadedBoneLightData = boneLightData;
    }

    private static final class IntUploadBuffer {
        private IntBuffer buffer = MemoryUtil.memAllocInt(16);

        private IntBuffer prepare(int[] source) {
            if (this.buffer.capacity() < source.length) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocInt(source.length);
            }

            this.buffer.clear();
            this.buffer.put(source);
            this.buffer.flip();
            return this.buffer;
        }
    }
}

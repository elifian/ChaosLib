package dev.elifian.chaoslib.gpu.backend;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.gpu.debug.ChaosGlDebug;
import org.jetbrains.annotations.Nullable;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.opengl.ARBTextureBufferObject;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

@OnlyIn(Dist.CLIENT)
public final class ChaosGpuInstanceDataStorage {
    public static final int PACKED_LIGHT_TEXTURE_UNIT = 5;
    public static final int EMISSIVE_STRENGTH_TEXTURE_UNIT = 6;
    public static final int POSE_BASE_TEXTURE_UNIT = 7;
    public static final int EMISSIVE_BASE_TEXTURE_UNIT = 8;
    public static final int BONE_LIGHT_TEXTURE_UNIT = 9;
    public static final int LIGHT_BASE_TEXTURE_UNIT = 10;
    public static final int INSTANCE_MATRIX_TEXTURE_UNIT = 13;
    public static final int INSTANCE_COLOR_TEXTURE_UNIT = 14;
    private static final ThreadLocal<IntUploadBuffer> PACKED_LIGHT_UPLOAD_BUFFER = ThreadLocal.withInitial(IntUploadBuffer::new);
    private static final ThreadLocal<FloatUploadBuffer> EMISSIVE_STRENGTH_UPLOAD_BUFFER = ThreadLocal.withInitial(FloatUploadBuffer::new);
    private static final ThreadLocal<IntUploadBuffer> POSE_BASE_UPLOAD_BUFFER = ThreadLocal.withInitial(IntUploadBuffer::new);
    private static final ThreadLocal<IntUploadBuffer> EMISSIVE_BASE_UPLOAD_BUFFER = ThreadLocal.withInitial(IntUploadBuffer::new);
    private static final ThreadLocal<IntUploadBuffer> BONE_LIGHT_UPLOAD_BUFFER = ThreadLocal.withInitial(IntUploadBuffer::new);
    private static final ThreadLocal<IntUploadBuffer> LIGHT_BASE_UPLOAD_BUFFER = ThreadLocal.withInitial(IntUploadBuffer::new);
    private static final ThreadLocal<FloatUploadBuffer> INSTANCE_MATRIX_UPLOAD_BUFFER = ThreadLocal.withInitial(FloatUploadBuffer::new);
    private static final ThreadLocal<FloatUploadBuffer> INSTANCE_COLOR_UPLOAD_BUFFER = ThreadLocal.withInitial(FloatUploadBuffer::new);
    private static int packedLightBufferId = -1;
    private static int packedLightTextureId = -1;
    private static int emissiveStrengthBufferId = -1;
    private static int emissiveStrengthTextureId = -1;
    private static int poseBaseBufferId = -1;
    private static int poseBaseTextureId = -1;
    private static int emissiveBaseBufferId = -1;
    private static int emissiveBaseTextureId = -1;
    private static int boneLightBufferId = -1;
    private static int boneLightTextureId = -1;
    private static int lightBaseBufferId = -1;
    private static int lightBaseTextureId = -1;
    private static int instanceMatrixBufferId = -1;
    private static int instanceMatrixTextureId = -1;
    private static int instanceColorBufferId = -1;
    private static int instanceColorTextureId = -1;
    private static int[] lastUploadedPackedLight;
    private static int lastUploadedPackedLightCount;
    private static float[] lastUploadedEmissiveStrength;
    private static int lastUploadedEmissiveStrengthCount;
    private static int[] lastUploadedPoseBase;
    private static int lastUploadedPoseBaseCount;
    private static int[] lastUploadedEmissiveBase;
    private static int lastUploadedEmissiveBaseCount;
    private static int[] lastUploadedBoneLight;
    private static int lastUploadedBoneLightCount;
    private static int[] lastUploadedLightBase;
    private static int lastUploadedLightBaseCount;
    private static float[] lastUploadedInstanceMatrices;
    private static int lastUploadedInstanceMatrixCount;
    private static float[] lastUploadedInstanceColors;
    private static int lastUploadedInstanceColorCount;
    private static int packedLightBufferCapacity;
    private static int emissiveStrengthBufferCapacity;
    private static int poseBaseBufferCapacity;
    private static int emissiveBaseBufferCapacity;
    private static int boneLightBufferCapacity;
    private static int lightBaseBufferCapacity;
    private static int instanceMatrixBufferCapacity;
    private static int instanceColorBufferCapacity;

    private ChaosGpuInstanceDataStorage() {
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.isTextureBufferSupported();
    }

    public static void invalidateAll() {
        deleteTextureAndBuffer(packedLightTextureId, packedLightBufferId);
        deleteTextureAndBuffer(emissiveStrengthTextureId, emissiveStrengthBufferId);
        deleteTextureAndBuffer(poseBaseTextureId, poseBaseBufferId);
        deleteTextureAndBuffer(emissiveBaseTextureId, emissiveBaseBufferId);
        deleteTextureAndBuffer(boneLightTextureId, boneLightBufferId);
        deleteTextureAndBuffer(lightBaseTextureId, lightBaseBufferId);
        deleteTextureAndBuffer(instanceMatrixTextureId, instanceMatrixBufferId);
        deleteTextureAndBuffer(instanceColorTextureId, instanceColorBufferId);
        packedLightTextureId = -1;
        packedLightBufferId = -1;
        emissiveStrengthTextureId = -1;
        emissiveStrengthBufferId = -1;
        poseBaseTextureId = -1;
        poseBaseBufferId = -1;
        emissiveBaseTextureId = -1;
        emissiveBaseBufferId = -1;
        boneLightTextureId = -1;
        boneLightBufferId = -1;
        lightBaseTextureId = -1;
        lightBaseBufferId = -1;
        instanceMatrixTextureId = -1;
        instanceMatrixBufferId = -1;
        instanceColorTextureId = -1;
        instanceColorBufferId = -1;
        lastUploadedPackedLight = null;
        lastUploadedPackedLightCount = 0;
        lastUploadedEmissiveStrength = null;
        lastUploadedEmissiveStrengthCount = 0;
        lastUploadedPoseBase = null;
        lastUploadedPoseBaseCount = 0;
        lastUploadedEmissiveBase = null;
        lastUploadedEmissiveBaseCount = 0;
        lastUploadedBoneLight = null;
        lastUploadedBoneLightCount = 0;
        lastUploadedLightBase = null;
        lastUploadedLightBaseCount = 0;
        lastUploadedInstanceMatrices = null;
        lastUploadedInstanceMatrixCount = 0;
        lastUploadedInstanceColors = null;
        lastUploadedInstanceColorCount = 0;
        packedLightBufferCapacity = 0;
        emissiveStrengthBufferCapacity = 0;
        poseBaseBufferCapacity = 0;
        emissiveBaseBufferCapacity = 0;
        boneLightBufferCapacity = 0;
        lightBaseBufferCapacity = 0;
        instanceMatrixBufferCapacity = 0;
        instanceColorBufferCapacity = 0;
    }

    public static @Nullable InstanceTextures uploadForInstancedShaders(
            int[] packedLightData,
            int packedLightCount,
            int[] poseBaseData,
            int poseBaseCount,
            int[] boneLightData,
            int boneLightCount,
            int[] lightBaseData,
            int lightBaseCount,
            float[] instanceMatrixData,
            int matrixFloatCount) {
        if (!isSupported()) {
            return null;
        }

        ensureInitialized();
        uploadPackedLightIfNeeded(packedLightData, packedLightCount);
        uploadPoseBaseIfNeeded(poseBaseData, poseBaseCount);
        uploadBoneLightIfNeeded(boneLightData, boneLightCount);
        uploadLightBaseIfNeeded(lightBaseData, lightBaseCount);
        uploadInstanceMatricesIfNeeded(instanceMatrixData, matrixFloatCount);
        return new InstanceTextures(
                packedLightTextureId,
                poseBaseTextureId,
                boneLightTextureId,
                lightBaseTextureId,
                instanceMatrixTextureId
        );
    }

    public record InstanceTextures(
            int packedLightTextureId,
            int poseBaseTextureId,
            int boneLightTextureId,
            int lightBaseTextureId,
            int instanceMatrixTextureId
    ) {
    }

    public static boolean bindInstanceMatrices(float[] instanceMatrixData, int matrixFloatCount) {
        if (!isSupported()) {
            return false;
        }

        ensureInitialized();
        uploadInstanceMatricesIfNeeded(instanceMatrixData, matrixFloatCount);
        bindTextureToUnit(INSTANCE_MATRIX_TEXTURE_UNIT, instanceMatrixTextureId);
        return true;
    }

    public static boolean bindForInstancedShaders(
            int[] packedLightData,
            int packedLightCount,
            float[] emissiveStrengthData,
            int emissiveStrengthCount,
            int[] poseBaseData,
            int poseBaseCount,
            int[] emissiveBaseData,
            int emissiveBaseCount,
            int[] boneLightData,
            int boneLightCount,
            int[] lightBaseData) {
        return bindForInstancedShaders(
                packedLightData,
                packedLightCount,
                emissiveStrengthData,
                emissiveStrengthCount,
                poseBaseData,
                poseBaseCount,
                emissiveBaseData,
                emissiveBaseCount,
                boneLightData,
                boneLightCount,
                lightBaseData,
                lightBaseData.length
        );
    }

    public static boolean bindForInstancedShaders(
            int[] packedLightData,
            int packedLightCount,
            float[] emissiveStrengthData,
            int emissiveStrengthCount,
            int[] poseBaseData,
            int poseBaseCount,
            int[] emissiveBaseData,
            int emissiveBaseCount,
            int[] boneLightData,
            int boneLightCount,
            int[] lightBaseData,
            int lightBaseCount) {
        return bindForInstancedShaders(
                packedLightData,
                packedLightCount,
                emissiveStrengthData,
                emissiveStrengthCount,
                poseBaseData,
                poseBaseCount,
                emissiveBaseData,
                emissiveBaseCount,
                boneLightData,
                boneLightCount,
                lightBaseData,
                lightBaseCount,
                EMPTY_INSTANCE_COLOR_DATA,
                0
        );
    }

    public static boolean bindForInstancedShaders(
            int[] packedLightData,
            int packedLightCount,
            float[] emissiveStrengthData,
            int emissiveStrengthCount,
            int[] poseBaseData,
            int poseBaseCount,
            int[] emissiveBaseData,
            int emissiveBaseCount,
            int[] boneLightData,
            int boneLightCount,
            int[] lightBaseData,
            int lightBaseCount,
            float[] instanceColorData,
            int instanceColorFloatCount) {
        if (!isSupported()) {
            return false;
        }

        ensureInitialized();
        uploadPackedLightIfNeeded(packedLightData, packedLightCount);
        uploadEmissiveStrengthIfNeeded(emissiveStrengthData, emissiveStrengthCount);
        uploadPoseBaseIfNeeded(poseBaseData, poseBaseCount);
        uploadEmissiveBaseIfNeeded(emissiveBaseData, emissiveBaseCount);
        uploadBoneLightIfNeeded(boneLightData, boneLightCount);
        uploadLightBaseIfNeeded(lightBaseData, lightBaseCount);
        uploadInstanceColorsIfNeeded(instanceColorData, instanceColorFloatCount);
        int activeTexture = GlStateManager._getActiveTexture();
        bindTextureToUnitRaw(PACKED_LIGHT_TEXTURE_UNIT, packedLightTextureId);
        bindTextureToUnitRaw(EMISSIVE_STRENGTH_TEXTURE_UNIT, emissiveStrengthTextureId);
        bindTextureToUnitRaw(POSE_BASE_TEXTURE_UNIT, poseBaseTextureId);
        bindTextureToUnitRaw(EMISSIVE_BASE_TEXTURE_UNIT, emissiveBaseTextureId);
        bindTextureToUnitRaw(BONE_LIGHT_TEXTURE_UNIT, boneLightTextureId);
        bindTextureToUnitRaw(LIGHT_BASE_TEXTURE_UNIT, lightBaseTextureId);
        bindTextureToUnitRaw(INSTANCE_COLOR_TEXTURE_UNIT, instanceColorTextureId);
        GlStateManager._activeTexture(activeTexture);
        return true;
    }

    public static void unbindSamplers() {
        int activeTexture = GlStateManager._getActiveTexture();
        unbindTexture(PACKED_LIGHT_TEXTURE_UNIT);
        unbindTexture(EMISSIVE_STRENGTH_TEXTURE_UNIT);
        unbindTexture(POSE_BASE_TEXTURE_UNIT);
        unbindTexture(EMISSIVE_BASE_TEXTURE_UNIT);
        unbindTexture(BONE_LIGHT_TEXTURE_UNIT);
        unbindTexture(LIGHT_BASE_TEXTURE_UNIT);
        unbindTexture(INSTANCE_MATRIX_TEXTURE_UNIT);
        unbindTexture(INSTANCE_COLOR_TEXTURE_UNIT);
        GlStateManager._activeTexture(activeTexture);
    }

    private static void ensureInitialized() {
        if (packedLightBufferId == -1) {
            packedLightBufferId = GL15.glGenBuffers();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.packedLight");
            packedLightTextureId = GL11.glGenTextures();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.packedLight");
        }
        if (emissiveStrengthBufferId == -1) {
            emissiveStrengthBufferId = GL15.glGenBuffers();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.emissiveStrength");
            emissiveStrengthTextureId = GL11.glGenTextures();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.emissiveStrength");
        }
        if (poseBaseBufferId == -1) {
            poseBaseBufferId = GL15.glGenBuffers();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.poseBase");
            poseBaseTextureId = GL11.glGenTextures();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.poseBase");
        }
        if (emissiveBaseBufferId == -1) {
            emissiveBaseBufferId = GL15.glGenBuffers();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.emissiveBase");
            emissiveBaseTextureId = GL11.glGenTextures();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.emissiveBase");
        }
        if (boneLightBufferId == -1) {
            boneLightBufferId = GL15.glGenBuffers();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.boneLight");
            boneLightTextureId = GL11.glGenTextures();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.boneLight");
        }
        if (lightBaseBufferId == -1) {
            lightBaseBufferId = GL15.glGenBuffers();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.lightBase");
            lightBaseTextureId = GL11.glGenTextures();
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.lightBase");
        }
        if (instanceMatrixBufferId != -1) {
            if (instanceColorBufferId == -1) {
                instanceColorBufferId = GL15.glGenBuffers();
                ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.instanceColor");
                instanceColorTextureId = GL11.glGenTextures();
                ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.instanceColor");
            }
            return;
        }

        instanceMatrixBufferId = GL15.glGenBuffers();
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.instanceMatrix");
        instanceMatrixTextureId = GL11.glGenTextures();
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.instanceMatrix");
        instanceColorBufferId = GL15.glGenBuffers();
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenBuffers.instanceColor");
        instanceColorTextureId = GL11.glGenTextures();
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.ensureInitialized.glGenTextures.instanceColor");
    }

    private static void uploadPackedLightIfNeeded(int[] packedLightData, int packedLightCount) {
        if (matches(lastUploadedPackedLight, lastUploadedPackedLightCount, packedLightData, packedLightCount)) {
            return;
        }

        IntBuffer buffer = PACKED_LIGHT_UPLOAD_BUFFER.get().prepare(packedLightData, packedLightCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, packedLightBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPackedLightIfNeeded.glBindBuffer");
        if (packedLightBufferCapacity < packedLightCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPackedLightIfNeeded.glBufferData");
            attachTextureBuffer(packedLightTextureId, GL30.GL_R32I, packedLightBufferId);
            packedLightBufferCapacity = packedLightCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPackedLightIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPackedLightIfNeeded.glBindBuffer.0");
        lastUploadedPackedLight = copy(lastUploadedPackedLight, packedLightData, packedLightCount);
        lastUploadedPackedLightCount = packedLightCount;
    }

    private static void uploadEmissiveStrengthIfNeeded(float[] emissiveStrengthData, int emissiveStrengthCount) {
        if (matches(lastUploadedEmissiveStrength, lastUploadedEmissiveStrengthCount, emissiveStrengthData, emissiveStrengthCount)) {
            return;
        }

        FloatBuffer buffer = EMISSIVE_STRENGTH_UPLOAD_BUFFER.get().prepare(emissiveStrengthData, emissiveStrengthCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, emissiveStrengthBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveStrengthIfNeeded.glBindBuffer");
        if (emissiveStrengthBufferCapacity < emissiveStrengthCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveStrengthIfNeeded.glBufferData");
            attachTextureBuffer(emissiveStrengthTextureId, GL30.GL_R32F, emissiveStrengthBufferId);
            emissiveStrengthBufferCapacity = emissiveStrengthCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveStrengthIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveStrengthIfNeeded.glBindBuffer.0");
        lastUploadedEmissiveStrength = copy(lastUploadedEmissiveStrength, emissiveStrengthData, emissiveStrengthCount);
        lastUploadedEmissiveStrengthCount = emissiveStrengthCount;
    }

    private static void uploadPoseBaseIfNeeded(int[] poseBaseData, int poseBaseCount) {
        if (matches(lastUploadedPoseBase, lastUploadedPoseBaseCount, poseBaseData, poseBaseCount)) {
            return;
        }

        IntBuffer buffer = POSE_BASE_UPLOAD_BUFFER.get().prepare(poseBaseData, poseBaseCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, poseBaseBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPoseBaseIfNeeded.glBindBuffer");
        if (poseBaseBufferCapacity < poseBaseCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPoseBaseIfNeeded.glBufferData");
            attachTextureBuffer(poseBaseTextureId, GL30.GL_R32I, poseBaseBufferId);
            poseBaseBufferCapacity = poseBaseCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPoseBaseIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadPoseBaseIfNeeded.glBindBuffer.0");
        lastUploadedPoseBase = copy(lastUploadedPoseBase, poseBaseData, poseBaseCount);
        lastUploadedPoseBaseCount = poseBaseCount;
    }

    private static void uploadEmissiveBaseIfNeeded(int[] emissiveBaseData, int emissiveBaseCount) {
        if (matches(lastUploadedEmissiveBase, lastUploadedEmissiveBaseCount, emissiveBaseData, emissiveBaseCount)) {
            return;
        }

        IntBuffer buffer = EMISSIVE_BASE_UPLOAD_BUFFER.get().prepare(emissiveBaseData, emissiveBaseCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, emissiveBaseBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveBaseIfNeeded.glBindBuffer");
        if (emissiveBaseBufferCapacity < emissiveBaseCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveBaseIfNeeded.glBufferData");
            attachTextureBuffer(emissiveBaseTextureId, GL30.GL_R32I, emissiveBaseBufferId);
            emissiveBaseBufferCapacity = emissiveBaseCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveBaseIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadEmissiveBaseIfNeeded.glBindBuffer.0");
        lastUploadedEmissiveBase = copy(lastUploadedEmissiveBase, emissiveBaseData, emissiveBaseCount);
        lastUploadedEmissiveBaseCount = emissiveBaseCount;
    }

    private static void uploadBoneLightIfNeeded(int[] boneLightData, int boneLightCount) {
        if (matches(lastUploadedBoneLight, lastUploadedBoneLightCount, boneLightData, boneLightCount)) {
            return;
        }

        IntBuffer buffer = BONE_LIGHT_UPLOAD_BUFFER.get().prepare(boneLightData, boneLightCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, boneLightBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadBoneLightIfNeeded.glBindBuffer");
        if (boneLightBufferCapacity < boneLightCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadBoneLightIfNeeded.glBufferData");
            attachTextureBuffer(boneLightTextureId, GL30.GL_R32I, boneLightBufferId);
            boneLightBufferCapacity = boneLightCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadBoneLightIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadBoneLightIfNeeded.glBindBuffer.0");
        lastUploadedBoneLight = copy(lastUploadedBoneLight, boneLightData, boneLightCount);
        lastUploadedBoneLightCount = boneLightCount;
    }

    private static void uploadLightBaseIfNeeded(int[] lightBaseData, int lightBaseCount) {
        if (matches(lastUploadedLightBase, lastUploadedLightBaseCount, lightBaseData, lightBaseCount)) {
            return;
        }

        IntBuffer buffer = LIGHT_BASE_UPLOAD_BUFFER.get().prepare(lightBaseData, lightBaseCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, lightBaseBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadLightBaseIfNeeded.glBindBuffer");
        if (lightBaseBufferCapacity < lightBaseCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadLightBaseIfNeeded.glBufferData");
            attachTextureBuffer(lightBaseTextureId, GL30.GL_R32I, lightBaseBufferId);
            lightBaseBufferCapacity = lightBaseCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadLightBaseIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadLightBaseIfNeeded.glBindBuffer.0");
        lastUploadedLightBase = copy(lastUploadedLightBase, lightBaseData, lightBaseCount);
        lastUploadedLightBaseCount = lightBaseCount;
    }

    private static void uploadInstanceMatricesIfNeeded(float[] instanceMatrixData, int matrixFloatCount) {
        if (matches(lastUploadedInstanceMatrices, lastUploadedInstanceMatrixCount, instanceMatrixData, matrixFloatCount)) {
            return;
        }

        FloatBuffer buffer = INSTANCE_MATRIX_UPLOAD_BUFFER.get().prepare(instanceMatrixData, matrixFloatCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, instanceMatrixBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceMatricesIfNeeded.glBindBuffer");
        if (instanceMatrixBufferCapacity < matrixFloatCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceMatricesIfNeeded.glBufferData");
            attachTextureBuffer(instanceMatrixTextureId, GL30.GL_RGBA32F, instanceMatrixBufferId);
            instanceMatrixBufferCapacity = matrixFloatCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceMatricesIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceMatricesIfNeeded.glBindBuffer.0");
        lastUploadedInstanceMatrices = copy(lastUploadedInstanceMatrices, instanceMatrixData, matrixFloatCount);
        lastUploadedInstanceMatrixCount = matrixFloatCount;
    }

    private static void uploadInstanceColorsIfNeeded(float[] instanceColorData, int instanceColorFloatCount) {
        if (matches(lastUploadedInstanceColors, lastUploadedInstanceColorCount, instanceColorData, instanceColorFloatCount)) {
            return;
        }

        FloatBuffer buffer = INSTANCE_COLOR_UPLOAD_BUFFER.get().prepare(instanceColorData, instanceColorFloatCount);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, instanceColorBufferId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceColorsIfNeeded.glBindBuffer");
        if (instanceColorBufferCapacity < instanceColorFloatCount) {
            GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, buffer, GL15.GL_DYNAMIC_DRAW);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceColorsIfNeeded.glBufferData");
            attachTextureBuffer(instanceColorTextureId, GL30.GL_RGBA32F, instanceColorBufferId);
            instanceColorBufferCapacity = instanceColorFloatCount;
        } else {
            GL15.glBufferSubData(GL31.GL_TEXTURE_BUFFER, 0L, buffer);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceColorsIfNeeded.glBufferSubData");
        }
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.uploadInstanceColorsIfNeeded.glBindBuffer.0");
        lastUploadedInstanceColors = copy(lastUploadedInstanceColors, instanceColorData, instanceColorFloatCount);
        lastUploadedInstanceColorCount = instanceColorFloatCount;
    }

    private static final float[] EMPTY_INSTANCE_COLOR_DATA = new float[0];

    private static boolean matches(int[] current, int currentCount, int[] incoming, int incomingCount) {
        if (current == null || currentCount != incomingCount) {
            return false;
        }
        for (int i = 0; i < incomingCount; i++) {
            if (current[i] != incoming[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean matches(float[] current, int currentCount, float[] incoming, int incomingCount) {
        if (current == null || currentCount != incomingCount) {
            return false;
        }
        for (int i = 0; i < incomingCount; i++) {
            if (Float.floatToIntBits(current[i]) != Float.floatToIntBits(incoming[i])) {
                return false;
            }
        }
        return true;
    }

    private static int[] copy(int[] target, int[] source, int count) {
        if (target == null || target.length < count) {
            target = new int[count];
        }
        System.arraycopy(source, 0, target, 0, count);
        return target;
    }

    private static float[] copy(float[] target, float[] source, int count) {
        if (target == null || target.length < count) {
            target = new float[count];
        }
        System.arraycopy(source, 0, target, 0, count);
        return target;
    }

    private static void bindTextureToUnit(int textureUnit, int textureId) {
        int activeTexture = GlStateManager._getActiveTexture();
        bindTextureToUnitRaw(textureUnit, textureId);
        GlStateManager._activeTexture(activeTexture);
    }

    private static void bindTextureToUnitRaw(int textureUnit, int textureId) {
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + textureUnit);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, textureId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.bindTextureToUnit.glBindTexture." + textureUnit);
    }

    private static void unbindTexture(int textureUnit) {
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + textureUnit);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.unbindTexture.glBindTexture.0." + textureUnit);
    }

    private static void attachTextureBuffer(int textureId, int internalFormat, int bufferId) {
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, textureId);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.attachTextureBuffer.glBindTexture");
        if (GL.getCapabilities().OpenGL31) {
            GL31.glTexBuffer(GL31.GL_TEXTURE_BUFFER, internalFormat, bufferId);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.attachTextureBuffer.glTexBuffer");
        } else {
            ARBTextureBufferObject.glTexBufferARB(ARBTextureBufferObject.GL_TEXTURE_BUFFER_ARB, internalFormat, bufferId);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.attachTextureBuffer.glTexBufferARB");
        }
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosGlDebug.check("ChaosGpuInstanceDataStorage.attachTextureBuffer.glBindTexture.0");
    }

    private static void deleteTextureAndBuffer(int textureId, int bufferId) {
        if (textureId != -1) {
            GL11.glDeleteTextures(textureId);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.deleteTextureAndBuffer.glDeleteTextures");
        }
        if (bufferId != -1) {
            GL15.glDeleteBuffers(bufferId);
            ChaosGlDebug.check("ChaosGpuInstanceDataStorage.deleteTextureAndBuffer.glDeleteBuffers");
        }
    }

    private static final class IntUploadBuffer {
        private IntBuffer buffer = MemoryUtil.memAllocInt(16);

        private IntBuffer prepare(int[] source, int length) {
            if (this.buffer.capacity() < length) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocInt(length);
            }

            this.buffer.clear();
            this.buffer.put(source, 0, length);
            this.buffer.flip();
            return this.buffer;
        }
    }

    private static final class FloatUploadBuffer {
        private FloatBuffer buffer = MemoryUtil.memAllocFloat(16);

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

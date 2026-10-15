package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import org.jetbrains.annotations.Nullable;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosGpuInstanceDataStorage {
    private static final int PACKED_LIGHT_LANE = 0;
    private static final int EMISSIVE_STRENGTH_LANE = 1;
    private static final int POSE_BASE_LANE = 2;
    private static final int EMISSIVE_BASE_LANE = 3;
    private static final int LIGHT_BASE_LANE = 4;
    private static final int INSTANCE_MATRIX_LANE = 5;
    private static final int INSTANCE_COLOR_LANE = 6;
    private static final ChaosGpuTextureBufferFormat[] INSTANCE_LANE_FORMATS = {
            ChaosGpuTextureBufferFormat.R32I,
            ChaosGpuTextureBufferFormat.R32F,
            ChaosGpuTextureBufferFormat.R32I,
            ChaosGpuTextureBufferFormat.R32I,
            ChaosGpuTextureBufferFormat.R32I,
            ChaosGpuTextureBufferFormat.RGBA32F,
            ChaosGpuTextureBufferFormat.RGBA32F
    };
    private static final int[] INSTANCE_LANE_TEXELS = {1, 1, 1, 1, 1, ChaosGpuLayout.MAT4_TEXELS, 1};
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static ChaosGpuStreamingTextureBuffer instances;
    private static ChaosGpuStreamingTextureBuffer boneLights;
    private static ChaosGpuStreamingTextureBuffer emissiveMasks;

    private ChaosGpuInstanceDataStorage() {
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.isTextureBufferSupported();
    }

    public static void invalidateAll() {
        if (instances != null) {
            instances.close();
            instances = null;
        }
        if (boneLights != null) {
            boneLights.close();
            boneLights = null;
        }
        if (emissiveMasks != null) {
            emissiveMasks.close();
            emissiveMasks = null;
        }
    }

    public static @Nullable InstanceTextures uploadForInstancedShaders(
            int instanceCount,
            int[] packedLightData,
            int[] poseBaseData,
            int[] boneLightData,
            int boneLightCount,
            int[] lightBaseData,
            int lightBaseCount,
            float[] instanceMatrixData) {
        int instanceBase = uploadInstances(
                instanceCount,
                packedLightData,
                poseBaseData,
                instanceMatrixData,
                null,
                boneLightData,
                boneLightCount,
                lightBaseData,
                lightBaseCount,
                null,
                null,
                0,
                null
        );
        if (instanceBase < 0) {
            return null;
        }
        return new InstanceTextures(
                instances.texture(PACKED_LIGHT_LANE),
                instances.texture(POSE_BASE_LANE),
                boneLights.texture(0),
                instances.texture(LIGHT_BASE_LANE),
                instances.texture(INSTANCE_MATRIX_LANE),
                instanceBase
        );
    }

    public record InstanceTextures(
            ChaosGpuTexture packedLightTextureId,
            ChaosGpuTexture poseBaseTextureId,
            ChaosGpuTexture boneLightTextureId,
            ChaosGpuTexture lightBaseTextureId,
            ChaosGpuTexture instanceMatrixTextureId,
            int instanceBase
    ) {
    }

    public static int uploadInstances(
            int instanceCount,
            int[] packedLightData,
            int[] poseBaseData,
            float[] instanceMatrixData,
            @Nullable float[] instanceColorData,
            @Nullable int[] boneLightData,
            int boneLightCount,
            @Nullable int[] lightBaseData,
            int lightBaseCount,
            @Nullable float[] emissiveStrengthData,
            @Nullable float[] emissiveMaskData,
            int emissiveMaskCount,
            @Nullable int[] emissiveBaseData) {
        if (!isSupported()) {
            return -1;
        }

        ensureInitialized();
        int boneLightBase = 0;
        if (boneLightData != null) {
            boneLightBase = boneLights.allocate(boneLightCount);
            if (boneLightBase < 0) {
                return -1;
            }
            if (!boneLights.write(0, boneLightBase, boneLightData, boneLightCount, 0)) {
                return -1;
            }
        }
        int emissiveMaskBase = 0;
        if (emissiveMaskData != null) {
            emissiveMaskBase = emissiveMasks.allocate(emissiveMaskCount);
            if (emissiveMaskBase < 0) {
                return -1;
            }
            if (!emissiveMasks.write(0, emissiveMaskBase, emissiveMaskData, emissiveMaskCount)) {
                return -1;
            }
        }

        int instanceBase = instances.allocate(instanceCount);
        if (instanceBase < 0) {
            return -1;
        }
        if (!instances.write(PACKED_LIGHT_LANE, instanceBase, packedLightData, instanceCount, 0)
                || !instances.write(POSE_BASE_LANE, instanceBase, poseBaseData, instanceCount, 0)
                || !instances.write(INSTANCE_MATRIX_LANE, instanceBase, instanceMatrixData,
                        instanceCount * ChaosGpuLayout.MAT4_FLOATS)
                || instanceColorData != null && !instances.write(INSTANCE_COLOR_LANE, instanceBase,
                        instanceColorData, instanceCount * ChaosGpuLayout.VEC4_FLOATS)
                || lightBaseData != null && !instances.write(LIGHT_BASE_LANE, instanceBase,
                        lightBaseData, lightBaseCount, boneLightBase)
                || emissiveStrengthData != null && !instances.write(EMISSIVE_STRENGTH_LANE, instanceBase,
                        emissiveStrengthData, instanceCount)
                || emissiveBaseData != null && !instances.write(EMISSIVE_BASE_LANE, instanceBase,
                        emissiveBaseData, instanceCount, emissiveMaskBase)) {
            return -1;
        }
        return instanceBase;
    }

    public static void bindForInstancedShaders(ChaosGpuPass pass, ChaosGpuTexture poseTexture) {
        apply(pass, BINDINGS.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_BONE_POSES, poseTexture)
                .textureBuffer(ChaosGpuLayout.UNIT_EMISSIVE_MASK, emissiveMasks.texture(0))
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_PACKED_LIGHT, instances.texture(PACKED_LIGHT_LANE))
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_EMISSIVE_STRENGTH,
                        instances.texture(EMISSIVE_STRENGTH_LANE))
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_POSE_BASE, instances.texture(POSE_BASE_LANE))
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_EMISSIVE_BASE, instances.texture(EMISSIVE_BASE_LANE))
                .textureBuffer(ChaosGpuLayout.UNIT_BONE_LIGHT, boneLights.texture(0))
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_LIGHT_BASE, instances.texture(LIGHT_BASE_LANE))
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_MATRIX, instances.texture(INSTANCE_MATRIX_LANE))
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_COLOR, instances.texture(INSTANCE_COLOR_LANE)));
    }

    public static void unbindSamplers(ChaosGpuPass pass) {
        apply(pass, BINDINGS.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_PACKED_LIGHT, null)
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_EMISSIVE_STRENGTH, null)
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_POSE_BASE, null)
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_EMISSIVE_BASE, null)
                .textureBuffer(ChaosGpuLayout.UNIT_BONE_LIGHT, null)
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_LIGHT_BASE, null)
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_MATRIX, null)
                .textureBuffer(ChaosGpuLayout.UNIT_INSTANCE_COLOR, null));
    }

    private static void ensureInitialized() {
        if (instances == null) {
            instances = new ChaosGpuStreamingTextureBuffer("ChaosGpuInstanceDataStorage.instances",
                    INSTANCE_LANE_FORMATS, INSTANCE_LANE_TEXELS);
        }
        if (boneLights == null) {
            boneLights = new ChaosGpuStreamingTextureBuffer("ChaosGpuInstanceDataStorage.boneLights",
                    ChaosGpuTextureBufferFormat.R32I, 1);
        }
        if (emissiveMasks == null) {
            emissiveMasks = new ChaosGpuStreamingTextureBuffer("ChaosGpuInstanceDataStorage.emissiveMasks",
                    ChaosGpuTextureBufferFormat.R32F, 1);
        }
    }

    private static void apply(ChaosGpuPass pass, ChaosGpuBindings bindings) {
        if (pass == null) {
            ChaosGpu.executor().bindHost(bindings);
        } else {
            pass.bind(bindings);
        }
    }
}

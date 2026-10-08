package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosGpuBoneResolveDispatcher {
    private static final ChaosGpuBoneResolveBackend COMPUTE_BACKEND = new ChaosGpuBoneComputeBackend();
    private static final ChaosGpuBoneResolveBackend TRANSFORM_FEEDBACK_BACKEND = new ChaosGpuBonePrepass();

    private ChaosGpuBoneResolveDispatcher() {
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.getResolvedBackendMode() != ChaosGpuRuntimePolicy.ResolvedBackendMode.NONE;
    }

    public static boolean usesResolvedBackend() {
        return isSupported();
    }

    public static void invalidateAll() {
        COMPUTE_BACKEND.invalidateAll();
        TRANSFORM_FEEDBACK_BACKEND.invalidateAll();
    }

    public static void invalidateLocalPose(Object localPoseData, ChaosGpuTexture localPoseTexture) {
        COMPUTE_BACKEND.invalidateLocalPose(localPoseData, localPoseTexture);
        TRANSFORM_FEEDBACK_BACKEND.invalidateLocalPose(localPoseData, localPoseTexture);
    }

    public static ChaosGpuRuntimePolicy.ResolvedBackendMode getResolvedBackendMode() {
        return ChaosGpuRuntimePolicy.getResolvedBackendMode();
    }

    public static void prewarm() {
        switch (getResolvedBackendMode()) {
            case COMPUTE -> COMPUTE_BACKEND.prewarm();
            case TRANSFORM_FEEDBACK -> TRANSFORM_FEEDBACK_BACKEND.prewarm();
            case NONE -> {
            }
        }
        ChaosGpuAnimationPoseStorage.prewarm();
        ChaosGpuLocatorDataStorage.prewarm();
    }

    public static ChaosGpuTexture resolveAndBind(ChaosGpuGeoMesh mesh, Object localPoseData) {
        ChaosGpuAnimationPoseStorage.ensureBatchFlushed();
        return switch (getResolvedBackendMode()) {
            case COMPUTE -> COMPUTE_BACKEND.resolveAndBind(mesh, localPoseData);
            case TRANSFORM_FEEDBACK -> TRANSFORM_FEEDBACK_BACKEND.resolveAndBind(mesh, localPoseData);
            case NONE -> null;
        };
    }

    public static float[] resolveAndRead(ChaosGpuGeoMesh mesh, Object localPoseData) {
        ChaosGpuAnimationPoseStorage.ensureBatchFlushed();
        return switch (getResolvedBackendMode()) {
            case COMPUTE -> COMPUTE_BACKEND.resolveAndRead(mesh, localPoseData);
            case TRANSFORM_FEEDBACK -> TRANSFORM_FEEDBACK_BACKEND.resolveAndRead(mesh, localPoseData);
            case NONE -> null;
        };
    }
}

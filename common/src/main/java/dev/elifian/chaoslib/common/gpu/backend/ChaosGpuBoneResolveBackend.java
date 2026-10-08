package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
interface ChaosGpuBoneResolveBackend {
    boolean isSupported();

    void invalidateAll();

    void invalidateLocalPose(Object localPoseData, ChaosGpuTexture localPoseTexture);

    ChaosGpuTexture resolveAndBind(ChaosGpuGeoMesh mesh, Object localPoseData);

    float[] resolveAndRead(ChaosGpuGeoMesh mesh, Object localPoseData);

    void prewarm();
}

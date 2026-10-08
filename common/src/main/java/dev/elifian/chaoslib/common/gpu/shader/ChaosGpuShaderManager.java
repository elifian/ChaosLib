package dev.elifian.chaoslib.common.gpu.shader;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstanceDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstancedPoseBatchStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuLocatorDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.gpu.animation.ChaosGpuAnimationPayloadCache;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuPoseDataCache;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuShaderPackRenderer;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import net.minecraft.client.renderer.ShaderInstance;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;

import java.io.IOException;

@ClientOnly
public final class ChaosGpuShaderManager {
    private static ShaderInstance geoShader;
    private static ShaderInstance geoInstancedShader;

    private ChaosGpuShaderManager() {
    }

    public static void invalidateRuntimeCaches() {
        ChaosGpuAnimationPayloadCache.clear();
        ChaosGpuGeoMesh.invalidateAll();
        ChaosGpuPoseDataCache.clear();
        ChaosGpuShaderPackRenderer.invalidateAll();
        ChaosGpuBoneResolveDispatcher.invalidateAll();
        ChaosGpuBoneDataStorage.invalidateAll();
        ChaosGpuInstanceDataStorage.invalidateAll();
        ChaosGpuInstancedPoseBatchStorage.invalidateAll();
        ChaosGpuAnimationPoseStorage.invalidateAll();
        ChaosGpuLocatorDataStorage.invalidateAll();
        ChaosGpuWorldLightVolumeStorage.invalidateAll();
        ChaosGpuWorldRenderDispatcher.invalidateQueuedBatches();
    }

    public static void registerShaders(ChaosShaderRegistry registry) {
        invalidateRuntimeCaches();

        registry.register(ChaosLib.id("geo_dynamic"), DefaultVertexFormat.NEW_ENTITY, shader -> geoShader = shader);
        registry.register(ChaosLib.id("geo_dynamic_instanced"), DefaultVertexFormat.NEW_ENTITY, shader -> geoInstancedShader = shader);
    }

    public static ShaderInstance getGeoShader() {
        return geoShader;
    }

    public static ShaderInstance getGeoInstancedShader() {
        return geoInstancedShader;
    }
}

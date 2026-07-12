package dev.elifian.chaoslib.gpu.shader;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuInstanceDataStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuInstancedPoseBatchStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuLocatorDataStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.gpu.animation.ChaosGpuAnimationPayloadCache;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.gpu.render.ChaosGpuPoseDataCache;
import dev.elifian.chaoslib.gpu.render.ChaosGpuShaderPackRenderer;
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import net.minecraft.client.renderer.ShaderInstance;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

@OnlyIn(Dist.CLIENT)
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

    public static void registerShaders(RegisterShadersEvent event) {
        invalidateRuntimeCaches();

        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), ChaosLib.id("geo_dynamic"), DefaultVertexFormat.NEW_ENTITY),
                    shader -> geoShader = shader
            );
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), ChaosLib.id("geo_dynamic_instanced"), DefaultVertexFormat.NEW_ENTITY),
                    shader -> geoInstancedShader = shader
            );
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to register Chaos GPU shader", exception);
        }
    }

    public static ShaderInstance getGeoShader() {
        return geoShader;
    }

    public static ShaderInstance getGeoInstancedShader() {
        return geoInstancedShader;
    }
}

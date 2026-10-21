package dev.elifian.chaoslib.common.gpu.shader;

import dev.elifian.chaoslib.common.gpu.animation.ChaosGpuAnimationPayloadCache;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstanceDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstancedPoseBatchStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuLocatorDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuPoseDataCache;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.platform.ClientOnly;
//#if MC < 26.3
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuShaderPackRenderer;
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
import net.minecraft.client.renderer.ShaderInstance;
//#endif

@ClientOnly
public final class ChaosGpuShaderManager {
//#if MC >= 26.3
    //$$ private static final String GEO_VERTEX_SHADER = "assets/chaoslib/shaders/internal/geo/geo_dynamic.vsh";
    //$$ private static final String GEO_INSTANCED_VERTEX_SHADER = "assets/chaoslib/shaders/internal/geo/geo_dynamic_instanced.vsh";
    //$$ private static final String GEO_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/geo/geo_dynamic.fsh";
    //$$ private static ChaosGpuGeoPipeline geoPipeline;
    //$$ private static ChaosGpuGeoPipeline geoInstancedPipeline;
//#else
    private static ShaderInstance geoShader;
    private static ShaderInstance geoInstancedShader;
//#endif

    private ChaosGpuShaderManager() {
    }

    public static void invalidateRuntimeCaches() {
        ChaosGpuAnimationPayloadCache.clear();
        ChaosGpuGeoMesh.invalidateAll();
        ChaosGpuPoseDataCache.clear();
//#if MC >= 26.3
        //$$ closePipelines();
//#else
        ChaosGpuShaderPackRenderer.invalidateAll();
//#endif
        ChaosGpuBoneResolveDispatcher.invalidateAll();
        ChaosGpuBoneDataStorage.invalidateAll();
        ChaosGpuInstanceDataStorage.invalidateAll();
        ChaosGpuInstancedPoseBatchStorage.invalidateAll();
        ChaosGpuAnimationPoseStorage.invalidateAll();
        ChaosGpuLocatorDataStorage.invalidateAll();
        ChaosGpuWorldLightVolumeStorage.invalidateAll();
        ChaosGpuWorldRenderDispatcher.invalidateQueuedBatches();
    }

//#if MC >= 26.3
    //$$ public static ChaosGpuGeoPipeline getGeoPipeline() {
        //$$ if (geoPipeline == null) {
            //$$ geoPipeline = ChaosGpuGeoPipeline.create("chaoslib_geo_dynamic", GEO_VERTEX_SHADER, GEO_FRAGMENT_SHADER);
        //$$ }
        //$$ return geoPipeline;
    //$$ }
//$$
    //$$ public static ChaosGpuGeoPipeline getGeoInstancedPipeline() {
        //$$ if (geoInstancedPipeline == null) {
            //$$ geoInstancedPipeline = ChaosGpuGeoPipeline.create("chaoslib_geo_dynamic_instanced", GEO_INSTANCED_VERTEX_SHADER, GEO_FRAGMENT_SHADER);
        //$$ }
        //$$ return geoInstancedPipeline;
    //$$ }
//$$
    //$$ private static void closePipelines() {
        //$$ if (geoPipeline != null) {
            //$$ geoPipeline.close();
            //$$ geoPipeline = null;
        //$$ }
        //$$ if (geoInstancedPipeline != null) {
            //$$ geoInstancedPipeline.close();
            //$$ geoInstancedPipeline = null;
        //$$ }
    //$$ }
//#else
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
//#endif
}

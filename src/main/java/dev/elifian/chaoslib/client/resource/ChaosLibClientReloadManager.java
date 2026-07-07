package dev.elifian.chaoslib.client.resource;

import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.client.model.baked.StaticGeoGeometry;
import dev.elifian.chaoslib.compat.oculus.OculusCompat;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.client.render.StaticOnlyBlockEntityRenderCache;
import dev.elifian.chaoslib.renderer.block.GeoBlockFrozenRenderHelper;
import net.minecraft.resource.ResourceManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibClientReloadManager {
    private ChaosLibClientReloadManager() {
    }

    public static void reload(ResourceManager resourceManager) {
        invalidateClientRuntime();
        GeoModel.reloadResourceCaches(resourceManager);
    }

    public static void invalidateClientRuntime() {
        GeoModel.clearTextureTransparencyProfiles();
        GeoModel.clearPoseCache();
        GeoModel.clearResourceCaches();
        StaticGeoGeometry.clearBakeCache();
        StaticOnlyBlockEntityRenderCache.clear();
        GeoBlockFrozenRenderHelper.clearAllCaches();
        ChaosGpuShaderManager.invalidateRuntimeCaches();
        OculusCompat.invalidateCaches();
    }
}

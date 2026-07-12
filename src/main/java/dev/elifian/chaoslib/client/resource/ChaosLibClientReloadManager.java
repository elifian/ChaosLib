package dev.elifian.chaoslib.client.resource;

import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.client.model.baked.StaticGeoGeometry;
import dev.elifian.chaoslib.compat.iris.IrisCompat;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.client.render.StaticOnlyBlockEntityRenderCache;
import dev.elifian.chaoslib.renderer.block.GeoBlockFrozenRenderHelper;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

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
        IrisCompat.invalidateCaches();
    }
}

package dev.elifian.chaoslib.client.resource;

import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.api.renderer.item.ChaosRetainedItemRenderer;
import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.engine.block.ChaosRetainedAppearanceRegistry;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderManager;
import net.minecraft.server.packs.resources.ResourceManager;

import dev.elifian.chaoslib.platform.ClientOnly;

@ClientOnly
public final class ChaosLibClientReloadManager {
    private ChaosLibClientReloadManager() {
    }

    public static void reload(ResourceManager resourceManager) {
        invalidateClientRuntime();
        GeoModel.reloadResourceCaches(resourceManager);
        ChaosRetainedAppearanceRegistry.reload(resourceManager);
    }

    public static void invalidateClientRuntime() {
        GeoModel.clearTextureTransparencyProfiles();
        GeoModel.clearPoseCache();
        GeoModel.clearResourceCaches();
        ChaosRetainedItemRenderer.clearCaches();
        ChaosGpuShaderManager.invalidateRuntimeCaches();
        IrisCompatInternal.invalidateCaches();
    }
}

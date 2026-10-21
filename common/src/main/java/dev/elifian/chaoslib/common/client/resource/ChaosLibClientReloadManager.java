package dev.elifian.chaoslib.common.client.resource;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlockInteraction;
import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.api.renderer.item.ChaosRetainedItemRenderer;
import dev.elifian.chaoslib.common.client.block.ChaosAnimatedBlockInteraction;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedAppearanceRegistry;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockCollision;
import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.server.packs.resources.ResourceManager;
//#if MC < 26.3
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
//#endif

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
//#if MC < 26.3
        IrisCompatInternal.invalidateCaches();
//#endif
        ChaosRetainedBlockInteraction.invalidateCaches();
        ChaosRetainedBlockCollision.invalidateCaches();
        ChaosAnimatedBlockInteraction.invalidateCaches();
    }
}

package dev.elifian.chaoslib.common.client.resource;

import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.api.renderer.item.ChaosRetainedItemRenderer;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedAppearanceRegistry;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxIndex;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosHitboxModels;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaVisuals;
import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.server.packs.resources.ResourceManager;
//#if MC >= 1.21.1 && MC < 26.3
//$$ import dev.elifian.chaoslib.common.engine.block.ChaosFluidGeometry;
//$$ import dev.elifian.chaoslib.common.engine.block.ChaosItemGeometry;
//$$ import dev.elifian.chaoslib.common.renderer.item.ChaosItemReplay;
//#endif

@ClientOnly
public final class ChaosLibClientReloadManager {
    private ChaosLibClientReloadManager() {
    }

    public static void reload(ResourceManager resourceManager) {
        invalidateClientRuntime();
        GeoModel.reloadResourceCaches(resourceManager);
        ChaosRetainedAppearanceRegistry.reload(resourceManager);
        ChaosVanillaVisuals.register();
    }

    public static void invalidateClientRuntime() {
        GeoModel.clearTextureTransparencyProfiles();
        GeoModel.clearPoseCache();
        GeoModel.clearResourceCaches();
        ChaosRetainedItemRenderer.clearCaches();
        ChaosGpuShaderManager.invalidateRuntimeCaches();
//#if MC >= 1.21.1 && MC < 26.3
        //$$ ChaosItemGeometry.clear();
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ ChaosFluidGeometry.clear();
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ ChaosItemReplay.clear();
//#endif
        ChaosVanillaVisuals.clearModels();
        ChaosHitboxModels.invalidateCaches();
        ChaosBlockHitboxIndex.invalidate();
    }
}

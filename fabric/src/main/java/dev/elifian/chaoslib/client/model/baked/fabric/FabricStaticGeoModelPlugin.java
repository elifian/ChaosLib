package dev.elifian.chaoslib.client.model.baked.fabric;

import dev.elifian.chaoslib.model.baked.StaticGeoModelRegistry;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Swaps every model ChaosLib registered as a static geo model for one the shared baker understands.
 * NeoForge gets there through the model json's "loader" field, which vanilla ignores.
 */
@ClientOnly
public final class FabricStaticGeoModelPlugin {
    private FabricStaticGeoModelPlugin() {
    }

    public static void register() {
        ModelLoadingPlugin.register(pluginContext ->
                pluginContext.modifyModelOnLoad().register(FabricStaticGeoModelPlugin::swapStaticGeoModel));
    }

    private static UnbakedModel swapStaticGeoModel(UnbakedModel model, ModelModifier.OnLoad.Context context) {
        if (!(model instanceof BlockModel blockModel)) {
            return model;
        }

        ResourceLocation modelId = resolveRegisteredId(context);
        return modelId == null ? model : new FabricStaticGeoUnbakedModel(modelId, blockModel);
    }

    @Nullable
    private static ResourceLocation resolveRegisteredId(ModelModifier.OnLoad.Context context) {
        ResourceLocation resourceId = context.resourceId();
        if (resourceId != null && StaticGeoModelRegistry.lookup(resourceId) != null) {
            return resourceId;
        }

        ModelResourceLocation topLevelId = context.topLevelId();
        if (topLevelId != null && StaticGeoModelRegistry.lookup(topLevelId) != null) {
            return topLevelId.id();
        }

        return null;
    }
}

package dev.elifian.chaoslib.client.model.baked.fabric;

import dev.elifian.chaoslib.client.model.baked.StaticGeoBakeContext;
import dev.elifian.chaoslib.client.model.baked.StaticGeoModelBaker;
import dev.elifian.chaoslib.model.baked.StaticGeoModelRegistry;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Bakes every model ChaosLib registered as a static geo model through the shared baker. NeoForge
 * gets there through the model json's "loader" field, which vanilla ignores.
 *
 * <p>The baked model is swapped rather than the unbaked one: the item model inherits from the block
 * model, and vanilla insists a BlockModel's parent is itself a BlockModel.</p>
 */
@ClientOnly
public final class FabricStaticGeoModelPlugin {
    private FabricStaticGeoModelPlugin() {
    }

    public static void register() {
        ModelLoadingPlugin.register(pluginContext ->
                pluginContext.modifyModelAfterBake().register(FabricStaticGeoModelPlugin::bakeStaticGeoModel));
    }

    @Nullable
    private static BakedModel bakeStaticGeoModel(@Nullable BakedModel model, ModelModifier.AfterBake.Context context) {
        ResourceLocation modelId = context.resourceId();
        if (modelId == null
                || !(context.sourceModel() instanceof BlockModel blockModel)
                || StaticGeoModelRegistry.lookup(modelId) == null) {
            return model;
        }

        return StaticGeoModelBaker.bake(
                new FabricBakeContext(modelId, blockModel),
                context.baker(),
                context.textureGetter(),
                context.settings(),
                ItemOverrides.EMPTY
        );
    }

    private record FabricBakeContext(ResourceLocation modelId, BlockModel source) implements StaticGeoBakeContext {
        @Override
        public String modelName() {
            return this.modelId.toString();
        }

        @Override
        public boolean hasMaterial(String name) {
            return this.source.hasTexture(name);
        }

        @Override
        public Material material(String name) {
            return this.source.getMaterial(name);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return this.source.hasAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return this.source.getGuiLight().lightLikeBlock();
        }

        @Override
        public boolean useBlockLight() {
            return this.source.getGuiLight().lightLikeBlock();
        }

        @Override
        @Nullable
        public ItemTransforms transforms() {
            return this.source.getTransforms();
        }

        @Override
        public Matrix4f rootTransform() {
            return new Matrix4f();
        }
    }
}

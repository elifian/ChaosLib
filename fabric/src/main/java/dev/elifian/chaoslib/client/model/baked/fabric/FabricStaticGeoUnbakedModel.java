package dev.elifian.chaoslib.client.model.baked.fabric;

import dev.elifian.chaoslib.client.model.baked.StaticGeoBakeContext;
import dev.elifian.chaoslib.client.model.baked.StaticGeoModelBaker;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.function.Function;

/**
 * The Fabric side of the {@code chaoslib:geo_model} loader: NeoForge picks our geometry up from the
 * model json's "loader" field, which vanilla ignores, so on Fabric the loaded block model is swapped
 * for this one and baked by the shared baker.
 */
@ClientOnly
public final class FabricStaticGeoUnbakedModel implements UnbakedModel {
    private final ResourceLocation modelId;
    private final BlockModel source;

    public FabricStaticGeoUnbakedModel(ResourceLocation modelId, BlockModel source) {
        this.modelId = modelId;
        this.source = source;
    }

    @Override
    public java.util.Collection<ResourceLocation> getDependencies() {
        return this.source.getDependencies();
    }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {
        this.source.resolveParents(resolver);
    }

    @Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> spriteGetter, ModelState modelState) {
        return StaticGeoModelBaker.bake(
                new FabricBakeContext(this.modelId, this.source),
                baker,
                spriteGetter,
                modelState,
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

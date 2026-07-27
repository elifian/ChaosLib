package dev.elifian.chaoslib.platform.fabric.model;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import dev.elifian.chaoslib.model.baked.StaticGeoBakedModel;
import dev.elifian.chaoslib.model.baked.StaticGeoItemPostTransform;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.rendering.data.v1.RenderAttachedBlockView;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Hands the shared static model to Fabric's chunk mesher. NeoForge passes the per-block-entity
 * render state as ModelData; on Fabric it arrives as a render attachment, so the quads are emitted
 * per block rather than returned from getQuads.
 */
@ClientOnly
public final class FabricStaticGeoBakedModel implements BakedModel, FabricBakedModel, StaticGeoItemPostTransform {
    private final StaticGeoBakedModel model;

    public FabricStaticGeoBakedModel(StaticGeoBakedModel model) {
        this.model = model;
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter blockView, BlockState state, BlockPos pos,
                               Supplier<RandomSource> randomSupplier, RenderContext context) {
        GeoStaticModelData.State staticState = resolveState(blockView, pos);
        for (RenderType renderLayer : this.model.getRenderLayers(state, staticState)) {
            RenderMaterial material = materialFor(renderLayer);
            emitQuads(context, this.model.getQuads(state, null, staticState, renderLayer), material, null);
            for (Direction face : Direction.values()) {
                emitQuads(context, this.model.getQuads(state, face, staticState, renderLayer), material, face);
            }
        }
    }

    private static RenderMaterial materialFor(RenderType renderLayer) {
        return RendererAccess.INSTANCE.getRenderer().materialFinder()
                .clear()
                .blendMode(blendModeFor(renderLayer))
                .find();
    }

    private static BlendMode blendModeFor(RenderType renderLayer) {
        if (renderLayer == RenderType.solid()) {
            return BlendMode.SOLID;
        }
        if (renderLayer == RenderType.cutoutMipped()) {
            return BlendMode.CUTOUT_MIPPED;
        }
        if (renderLayer == RenderType.translucent()) {
            return BlendMode.TRANSLUCENT;
        }

        return BlendMode.CUTOUT;
    }

    @Override
    public void emitItemQuads(net.minecraft.world.item.ItemStack stack, Supplier<RandomSource> randomSupplier,
                              RenderContext context) {
        RenderMaterial material = materialFor(RenderType.cutout());
        emitQuads(context, this.model.getQuads(null, null, null, null), material, null);
    }

    private static void emitQuads(RenderContext context, List<BakedQuad> quads, RenderMaterial material,
                                  @Nullable Direction cullFace) {
        for (BakedQuad quad : quads) {
            context.getEmitter().fromVanilla(quad, material, cullFace).emit();
        }
    }

    @Nullable
    private static GeoStaticModelData.State resolveState(BlockAndTintGetter blockView, BlockPos pos) {
        if (!(blockView instanceof RenderAttachedBlockView attachedView)) {
            return null;
        }

        Object attachment = attachedView.getBlockEntityRenderAttachment(pos);
        return attachment instanceof GeoStaticModelData.State state ? state : null;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction face, RandomSource random) {
        return this.model.getQuads(state, face, null, null);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return this.model.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return this.model.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return this.model.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return this.model.isCustomRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return this.model.getParticleIcon();
    }

    @Override
    public ItemTransforms getTransforms() {
        return this.model.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return this.model.getOverrides();
    }

    public BakedModel applyTransform(ItemDisplayContext transformType, PoseStack poseStack, boolean applyLeftHandTransform) {
        this.model.applyTransform(transformType, poseStack, applyLeftHandTransform);
        return this;
    }

    @Override
    public void applyStaticGeoItemPostTransform(PoseStack poseStack) {
        this.model.applyStaticGeoItemPostTransform(poseStack);
    }
}

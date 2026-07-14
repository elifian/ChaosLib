package dev.elifian.chaoslib.platform.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.renderer.block.GeoBlockFrozenRenderHelper;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.client.model.baked.StaticGeoModelBaker;
import dev.elifian.chaoslib.model.baked.StaticGeoBakedModel;
import dev.elifian.chaoslib.platform.fabric.model.FabricStaticGeoBakedModel;
import dev.elifian.chaoslib.platform.render.GeoFrozenRenderSupport;
import dev.elifian.chaoslib.platform.services.StaticModelHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Fabric has no equivalent of NeoForge's baked-model extensions, so static baking is off:
 * block entities always render through the live geo path.
 */
public final class FabricStaticModelHelper implements StaticModelHelper {
    @Override
    public <T extends BlockEntity & GeoBlockEntity> GeoFrozenRenderSupport<T> createFrozenRenderSupport() {
        return new GeoBlockFrozenRenderHelper<>();
    }

    @Override
    public void clearStaticRenderCaches() {
        StaticGeoModelBaker.clearBakeCache();
    }

    @Override
    public void requestModelDataUpdate(BlockEntity blockEntity) {
        if (blockEntity.getLevel() == null || !blockEntity.getLevel().isClientSide()) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.levelRenderer != null) {
            client.levelRenderer.setBlocksDirty(
                    blockEntity.getBlockPos().getX(), blockEntity.getBlockPos().getY(), blockEntity.getBlockPos().getZ(),
                    blockEntity.getBlockPos().getX(), blockEntity.getBlockPos().getY(), blockEntity.getBlockPos().getZ());
        }
    }

    @Override
    public BakedModel wrapStaticModel(StaticGeoBakedModel model) {
        return new FabricStaticGeoBakedModel(model);
    }

    @Override
    public void renderStaticModel(PoseStack poseStack, MultiBufferSource bufferSource, BlockState state,
                                  BakedModel model, RandomSource random, int packedLight, int packedOverlay) {
        RenderType layer = ItemBlockRenderTypes.getChunkRenderType(state);
        VertexConsumer consumer = bufferSource.getBuffer(layer);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(
                poseStack.last(), consumer, state, model, 1.0f, 1.0f, 1.0f, packedLight, packedOverlay);
    }


}

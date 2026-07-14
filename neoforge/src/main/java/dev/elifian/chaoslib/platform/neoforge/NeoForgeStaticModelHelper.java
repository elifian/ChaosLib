package dev.elifian.chaoslib.platform.neoforge;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.client.model.baked.StaticGeoGeometry;
import dev.elifian.chaoslib.platform.render.GeoFrozenRenderSupport;
import dev.elifian.chaoslib.platform.services.StaticModelHelper;
import dev.elifian.chaoslib.renderer.block.GeoBlockFrozenRenderHelper;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

public final class NeoForgeStaticModelHelper implements StaticModelHelper {
    @Override
    public <T extends BlockEntity & GeoBlockEntity> GeoFrozenRenderSupport<T> createFrozenRenderSupport() {
        return new GeoBlockFrozenRenderHelper<>();
    }

    @Override
    public void clearStaticRenderCaches() {
        GeoBlockFrozenRenderHelper.clearAllCaches();
        StaticGeoGeometry.clearBakeCache();
    }

    @Override
    public void requestModelDataUpdate(BlockEntity blockEntity) {
        blockEntity.requestModelDataUpdate();
    }

    @Override
    public <T extends BlockEntity> AABB getRenderBoundingBox(BlockEntityRenderer<T> renderer, T blockEntity) {
        return renderer.getRenderBoundingBox(blockEntity);
    }
}

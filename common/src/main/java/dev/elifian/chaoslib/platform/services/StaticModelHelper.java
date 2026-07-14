package dev.elifian.chaoslib.platform.services;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.platform.render.GeoFrozenRenderSupport;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * Static baked-model support. NeoForge bakes geo models into chunk meshes through its
 * geometry loader; Fabric has no equivalent yet, so it supplies no-op implementations
 * and block entities always render through the live geo path.
 */
public interface StaticModelHelper {
    <T extends BlockEntity & GeoBlockEntity> GeoFrozenRenderSupport<T> createFrozenRenderSupport();

    /**
     * Drops every cache that holds baked static geometry (config change, resource reload).
     */
    void clearStaticRenderCaches();

    /**
     * Asks the chunk mesher to re-read the block entity's static model data. No-op where
     * static baking is unavailable.
     */
    void requestModelDataUpdate(BlockEntity blockEntity);

    /**
     * Returns the box the renderer draws within, which the enclosed-block culling test needs.
     */
    <T extends BlockEntity> AABB getRenderBoundingBox(BlockEntityRenderer<T> renderer, T blockEntity);
}

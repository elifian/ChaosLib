package dev.elifian.chaoslib.renderer.block;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.animatable.state.GeoRenderStateTracker;
import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import dev.elifian.chaoslib.model.baked.StaticGeoRenderMode;
import dev.elifian.chaoslib.model.baked.neoforge.NeoForgeGeoModelProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Resolves static baked render state for a block entity.
 */
public final class StaticGeoRenderStateResolver {
    public ModelData resolve(GeoBlockEntity blockEntity) {
        if (!(blockEntity instanceof BlockEntity vanillaBlockEntity)) {
            return ModelData.EMPTY;
        }

        GeoRenderStateAccess renderState = (GeoRenderStateAccess) vanillaBlockEntity;
        BlockState state = vanillaBlockEntity.getBlockState();
        long worldTime = vanillaBlockEntity.getLevel() != null ? vanillaBlockEntity.getLevel().getGameTime() : Long.MIN_VALUE;
        if (renderState.getGeoModelDataLastWorldTime() == worldTime
                && renderState.getGeoCachedModelData() instanceof ModelData cached) {
            return cached;
        }

        if (vanillaBlockEntity.getLevel() != null && vanillaBlockEntity.getLevel().isClientSide()) {
            GeoRenderStateTracker.isActive(blockEntity);
        }
        GeoStaticModelData.State staticState = new GeoStaticModelData.State(
                renderState.isGeoModelDataOnly() ? StaticGeoRenderMode.ALL_BONES : blockEntity.getGeoStaticRenderMode(state),
                blockEntity.getStaticPoseKey(state)
        );
        ModelData resolved = staticState.isEmpty()
                ? ModelData.EMPTY
                : ModelData.builder().with(NeoForgeGeoModelProperties.STATE, staticState).build();
        renderState.setGeoModelDataLastWorldTime(worldTime);
        renderState.setGeoCachedStaticModelDataState(staticState);
        renderState.setGeoCachedModelData(resolved);
        return resolved;
    }
}

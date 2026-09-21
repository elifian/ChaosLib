package dev.elifian.chaoslib.mixin.render.client;

import dev.elifian.chaoslib.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlockEntity;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlockEntityManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.level.Level;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(BlockEntity.class)
abstract class BlockEntityMixin implements GeoRenderStateAccess {
    @Unique
    private BlockState geoCachedFacingState;
    @Unique
    private Object geoCachedFacingValue;
    @Unique
    private BlockPos geoEnclosedCullPos;
    @Unique
    private BlockState geoEnclosedCullState;
    @Unique
    private boolean geoEnclosedCullValue;

    @Inject(method = "setBlockState", at = @At("HEAD"))
    private void invalidateGeoRenderCaches(BlockState state, CallbackInfo info) {
        if (!((Object) this instanceof GeoBlockEntity)) {
            return;
        }
        this.geoEnclosedCullPos = null;
        this.geoEnclosedCullState = null;
        this.geoCachedFacingState = null;
    }

    @Inject(method = "setLevel", at = @At("TAIL"))
    private void registerPopulationRenderer(Level level, CallbackInfo info) {
        if ((Object) this instanceof ChaosRetainedBlockEntity population && level.isClientSide) {
            ChaosRetainedBlockEntityManager.markDirty((BlockEntity) (Object) population);
        }
    }

    @Inject(method = "setChanged", at = @At("TAIL"))
    private void updatePopulationRenderer(CallbackInfo info) {
        if ((Object) this instanceof ChaosRetainedBlockEntity population) {
            ChaosRetainedBlockEntityManager.markDirty((BlockEntity) (Object) population);
        }
    }

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void removePopulationRenderer(CallbackInfo info) {
        if ((Object) this instanceof ChaosRetainedBlockEntity population) {
            ChaosRetainedBlockEntityManager.remove((BlockEntity) (Object) population);
        }
    }

    @Override
    public BlockState getGeoCachedFacingState() {
        return this.geoCachedFacingState;
    }

    @Override
    public void setGeoCachedFacingState(BlockState state) {
        this.geoCachedFacingState = state;
    }

    @Override
    public Object getGeoCachedFacingValue() {
        return this.geoCachedFacingValue;
    }

    @Override
    public void setGeoCachedFacingValue(Object value) {
        this.geoCachedFacingValue = value;
    }

    @Override
    public BlockPos getGeoEnclosedCullPos() {
        return this.geoEnclosedCullPos;
    }

    @Override
    public void setGeoEnclosedCullPos(BlockPos pos) {
        this.geoEnclosedCullPos = pos;
    }

    @Override
    public BlockState getGeoEnclosedCullState() {
        return this.geoEnclosedCullState;
    }

    @Override
    public void setGeoEnclosedCullState(BlockState state) {
        this.geoEnclosedCullState = state;
    }

    @Override
    public boolean getGeoEnclosedCullValue() {
        return this.geoEnclosedCullValue;
    }

    @Override
    public void setGeoEnclosedCullValue(boolean value) {
        this.geoEnclosedCullValue = value;
    }
}

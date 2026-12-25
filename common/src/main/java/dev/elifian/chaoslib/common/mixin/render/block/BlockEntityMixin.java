package dev.elifian.chaoslib.common.mixin.render.block;

import dev.elifian.chaoslib.common.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityLiveVisual;
import dev.elifian.chaoslib.common.renderer.hook.BlockEntityHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(BlockEntity.class)
abstract class BlockEntityMixin implements GeoRenderStateAccess, ChaosBlockEntityLiveVisual {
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
    @Unique
    private ChaosBlockEntityVisual.Residual chaoslib$liveResidual;

    @Inject(method = "setBlockState", at = @At("HEAD"))
    private void invalidateGeoRenderCaches(BlockState state, CallbackInfo info) {
        BlockEntityHooks.invalidateRenderCaches((BlockEntity) (Object) this);
        BlockEntityHooks.updateBlockEntityVisual((BlockEntity) (Object) this);
    }

    @Inject(method = "setLevel", at = @At("TAIL"))
    private void registerPopulationRenderer(Level level, CallbackInfo info) {
        BlockEntityHooks.registerRetainedBlockEntity((BlockEntity) (Object) this, level);
    }

    @Inject(method = "setChanged", at = @At("TAIL"))
    private void updatePopulationRenderer(CallbackInfo info) {
        BlockEntityHooks.updateRetainedBlockEntity((BlockEntity) (Object) this);
    }

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void removePopulationRenderer(CallbackInfo info) {
        BlockEntityHooks.removeRetainedBlockEntity((BlockEntity) (Object) this);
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

    @Override
    public ChaosBlockEntityVisual.Residual chaoslib$liveResidual() {
        return this.chaoslib$liveResidual;
    }

    @Override
    public void chaoslib$setLiveResidual(ChaosBlockEntityVisual.Residual residual) {
        this.chaoslib$liveResidual = residual;
    }
}

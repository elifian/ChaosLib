package dev.elifian.chaoslib.common.animatable.state;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public interface GeoRenderStateAccess {
    BlockState getGeoCachedFacingState();

    void setGeoCachedFacingState(BlockState state);

    Object getGeoCachedFacingValue();

    void setGeoCachedFacingValue(Object value);

    BlockPos getGeoEnclosedCullPos();

    void setGeoEnclosedCullPos(BlockPos pos);

    BlockState getGeoEnclosedCullState();

    void setGeoEnclosedCullState(BlockState state);

    boolean getGeoEnclosedCullValue();

    void setGeoEnclosedCullValue(boolean value);
}

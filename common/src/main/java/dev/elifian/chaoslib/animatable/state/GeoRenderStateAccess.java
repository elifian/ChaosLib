package dev.elifian.chaoslib.animatable.state;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Client render caches attached to vanilla block entities. */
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

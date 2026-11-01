package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.LevelReader;
//$$ import net.minecraft.world.level.ScheduledTickAccess;
//#else
import net.minecraft.world.level.LevelAccessor;
//#endif

/**
 * Water sharing a block with a retained model, like a waterlogged chest. Add {@link #WATERLOGGED} to the state
 * definition, implement SimpleWaterloggedBlock and forward placement, getFluidState and updateShape here.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosWaterlogging {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private ChaosWaterlogging() {
    }

    /** Fills the state with water when placed into a water source. */
    public static BlockState placementState(BlockState state, BlockPlaceContext context) {
        boolean isInWater = context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER;
        return state.setValue(WATERLOGGED, isInWater);
    }

    public static FluidState fluidState(BlockState state) {
        return isWaterlogged(state) ? Fluids.WATER.getSource(false) : Fluids.EMPTY.defaultFluidState();
    }

    /** Keeps the held water flowing into changed neighbours; call from updateShape. */

    public static boolean isWaterlogged(BlockState state) {
        return state.hasProperty(WATERLOGGED) && state.getValue(WATERLOGGED);
    }

    /** True for a source, flowing water or any waterlogged block. */
    public static boolean isWaterFilled(BlockGetter level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    /** Water surface height above the block bottom, 0-1, or 0 without water. */
    public static float waterHeight(BlockGetter level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) ? fluid.getHeight(level, pos) : 0.0f;
    }

//#if MC >= 26.3
    //$$ public static void scheduleFlow(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos) {
        //$$ if (isWaterlogged(state)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
    //$$ }
//#else
    public static void scheduleFlow(BlockState state, LevelAccessor level, BlockPos pos) {
        if (isWaterlogged(state)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
    }
//#endif
}

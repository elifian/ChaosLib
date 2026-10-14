package dev.elifian.chaoslib.common.api.blockdata;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server logic over time without a block entity, on vanilla scheduled ticks: saved with the chunk, paused while it
 * is unloaded and free while the block sleeps. {@link #tickData} replaces Block.tick; the first tick is scheduled on
 * placement, and anything that gives the block work, such as a changed container, calls {@link #wake}.
 */
@ChaosApi.Since("2.2.0")
public interface BlockDataTickingBlock {
    /** Returned from {@link #tickData} to stop ticking until {@link #wake} is called. */
    int SLEEP = -1;

    /**
     * Runs one tick of this block's logic.
     *
     * @return ticks until the next call (values below 1 run next tick), or {@link #SLEEP}
     */
    int tickData(ServerLevel level, BlockPos pos, BlockState state);

    /** Delay before the first tick after placement, or {@link #SLEEP} to start asleep. */
    default int firstTickDelay(ServerLevel level, BlockPos pos, BlockState state) {
        return 1;
    }

    /**
     * Schedules a tick for the next game tick. An already pending tick keeps its time, so a block polling with a
     * long back-off should return short delays while busy.
     */
    static void wake(ServerLevel level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        if (block instanceof BlockDataTickingBlock && !level.getBlockTicks().hasScheduledTick(pos, block)) {
            level.scheduleTick(pos, block, 1);
        }
    }
}

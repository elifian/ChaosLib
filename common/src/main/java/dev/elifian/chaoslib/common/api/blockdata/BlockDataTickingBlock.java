package dev.elifian.chaoslib.common.api.blockdata;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that runs server logic over time without a {@code BlockEntity}.
 *
 * <p>Ticks ride on vanilla's scheduled block ticks: they are persisted with the chunk, stop while the chunk is
 * unloaded and cost nothing while the block sleeps. A block is only ever on the schedule when it asked to be,
 * so a thousand idle machines cost nothing, unlike a thousand ticking block entities.
 *
 * <p>{@link #tickData} replaces {@code Block#tick} for implementing blocks. The first tick is scheduled when
 * the block is placed; anything else that changes what the block should do (its container was modified, a
 * neighbour produced input) calls {@link #wake}.
 */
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
     * Schedules a tick next game tick for the ticking block at {@code pos}. A tick that is already pending
     * keeps its time, so a block that polls on a long back-off should return short delays while busy.
     */
    static void wake(ServerLevel level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        if (block instanceof BlockDataTickingBlock && !level.getBlockTicks().hasScheduledTick(pos, block)) {
            level.scheduleTick(pos, block, 1);
        }
    }
}

package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.api.blockdata.BlockData;
import dev.elifian.chaoslib.api.blockdata.BlockDataTickingBlock;
import dev.elifian.chaoslib.api.blockdata.network.BlockNetworkNode;
import dev.elifian.chaoslib.api.blockdata.network.BlockNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Deque;

/**
 * Entry points used by the block data mixin, so every injection stays a single call.
 *
 * <p>The old block is captured at method entry and compared against the new one at return: a same-block state
 * change (toggling a property) must not clear block data. A stack keeps this correct across reentrant
 * {@code setBlock} calls.
 */
public final class LevelBlockDataHooks {
    private LevelBlockDataHooks() {
    }

    /** Remembers the block currently occupying the position, before vanilla replaces it. */
    public static void captureOldBlock(Level level, Deque<Block> retainedOldBlocks, BlockPos pos) {
        retainedOldBlocks.push(level.getBlockState(pos).getBlock());
    }

    /**
     * After a successful server-side change: wipes block data when the block changed identity, starts ticking
     * a newly placed {@link BlockDataTickingBlock} and reports the change to block networks.
     */
    public static void onBlockChanged(Level level, Deque<Block> retainedOldBlocks, BlockPos pos,
            BlockState state, @Nullable Boolean changed) {
        Block oldBlock = retainedOldBlocks.pop();
        if (!Boolean.TRUE.equals(changed) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        Block newBlock = state.getBlock();
        boolean identityChanged = oldBlock != newBlock;
        if (identityChanged) {
            BlockData.onBlockIdentityChanged(serverLevel, pos);
            if (newBlock instanceof BlockDataTickingBlock ticking) {
                int delay = ticking.firstTickDelay(serverLevel, pos, state);
                if (delay != BlockDataTickingBlock.SLEEP) {
                    serverLevel.scheduleTick(pos, newBlock, Math.max(1, delay));
                }
            }
        }
        // A node's connections may depend on its state, so its state changes count too.
        if (identityChanged || newBlock instanceof BlockNetworkNode) {
            BlockNetworks.of(serverLevel).onBlockChanged(pos, state);
        }
    }
}

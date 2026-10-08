package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.api.blockdata.BlockData;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataTickingBlock;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworkNode;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Deque;

public final class LevelBlockDataHooks {
    private LevelBlockDataHooks() {
    }

    public static void captureOldBlock(Level level, Deque<Block> retainedOldBlocks, BlockPos pos) {
        retainedOldBlocks.push(level.getBlockState(pos).getBlock());
    }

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
        if (identityChanged || newBlock instanceof BlockNetworkNode) {
            BlockNetworks.of(serverLevel).onBlockChanged(pos, state);
        }
    }
}

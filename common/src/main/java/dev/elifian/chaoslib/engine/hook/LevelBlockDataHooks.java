package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.api.blockdata.BlockData;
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
 * <p>The retained-block stack lives on the mixed-in {@link Level} instance and is handed in by the mixin;
 * a same-block state mutation (e.g. toggling a blockstate property) must <em>not</em> clear block data, so
 * the old block is captured at method entry and compared against the new one at return. A stack (rather
 * than a single field) keeps this correct across whatever reentrant {@code setBlock} calls vanilla or other
 * mods may trigger while this call is still on the stack.
 */
public final class LevelBlockDataHooks {
    private LevelBlockDataHooks() {
    }

    /** Remembers the block currently occupying the position, before vanilla replaces it. */
    public static void captureOldBlock(Level level, Deque<Block> retainedOldBlocks, BlockPos pos) {
        retainedOldBlocks.push(level.getBlockState(pos).getBlock());
    }

    /** Wipes {@link BlockData} at the position when the block occupying it actually changed identity. */
    public static void invalidateOnBlockChanged(Level level, Deque<Block> retainedOldBlocks, BlockPos pos,
            BlockState state, @Nullable Boolean changed) {
        Block oldBlock = retainedOldBlocks.pop();
        if (Boolean.TRUE.equals(changed) && oldBlock != state.getBlock() && level instanceof ServerLevel serverLevel) {
            BlockData.onBlockIdentityChanged(serverLevel, pos);
        }
    }
}

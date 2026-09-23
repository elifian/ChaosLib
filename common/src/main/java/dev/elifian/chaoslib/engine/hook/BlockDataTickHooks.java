package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.api.blockdata.BlockDataTickingBlock;
import dev.elifian.chaoslib.api.blockdata.network.BlockNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Entry points for the server tick mixins. */
public final class BlockDataTickHooks {
    private BlockDataTickHooks() {
    }

    /** Runs a {@link BlockDataTickingBlock}'s scheduled tick; returns whether vanilla's tick must be skipped. */
    public static boolean runScheduledTick(BlockState state, ServerLevel level, BlockPos pos) {
        if (!(state.getBlock() instanceof BlockDataTickingBlock ticking)) {
            return false;
        }
        int next = ticking.tickData(level, pos, state);
        if (next != BlockDataTickingBlock.SLEEP) {
            level.scheduleTick(pos, state.getBlock(), Math.max(1, next));
        }
        return true;
    }

    /** Wakes networks next to a vanilla block entity whose contents changed. */
    public static void onBlockEntityChanged(@Nullable Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            BlockNetworks.of(serverLevel).wakeAround(pos);
        }
    }

    /** Advances the level's block networks once per level tick. */
    public static void tickNetworks(ServerLevel level) {
        BlockNetworks.of(level).tick();
    }
}

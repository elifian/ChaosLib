package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.api.blockdata.BlockDataTickingBlock;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class BlockDataTickHooks {
    private BlockDataTickHooks() {
    }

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

    public static void onBlockEntityChanged(@Nullable Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            BlockNetworks.of(serverLevel).wakeAround(pos);
        }
    }

    public static void tickNetworks(ServerLevel level) {
        BlockNetworks.of(level).tick();
    }
}

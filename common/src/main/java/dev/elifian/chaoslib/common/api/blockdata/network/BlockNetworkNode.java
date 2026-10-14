package dev.elifian.chaoslib.common.api.blockdata.network;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

/**
 * Pipe, cable or relay block of a {@link BlockNetwork}, without a block entity or ticks. Adjacent nodes of one type
 * that connect towards each other form a network; any other non-air neighbour a node connects to is an
 * {@link BlockNetwork.Endpoint}.
 */
@ChaosApi.Since("2.2.0")
public interface BlockNetworkNode {
    /** Network type of the state, null when the state is not a node. */
    @Nullable
    BlockNetworkType<?> networkType(BlockState state);

    /** A block state property can make the connection configurable. */
    default boolean connects(BlockState state, Direction side) {
        return true;
    }
}

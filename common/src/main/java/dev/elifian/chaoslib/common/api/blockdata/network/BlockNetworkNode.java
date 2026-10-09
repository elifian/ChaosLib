package dev.elifian.chaoslib.common.api.blockdata.network;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

/**
 * A block that is part of a {@link BlockNetwork}: a pipe, cable or relay segment. Implemented by the
 * {@code Block}; nodes need no block entity and never tick themselves.
 *
 * <p>Adjacent nodes of the same type that both {@link #connects} towards each other form one network. Every
 * other non-air neighbour a node connects towards becomes an {@link BlockNetwork.Endpoint}.
 */
public interface BlockNetworkNode {
    /** The network this state belongs to, or {@code null} when this state is not a node. */
    @Nullable
    BlockNetworkType<?> networkType(BlockState state);

    /** Whether this node links towards {@code side}; a {@code BlockState} property can make it configurable. */
    default boolean connects(BlockState state, Direction side) {
        return true;
    }
}

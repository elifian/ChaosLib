package dev.elifian.chaoslib.common.api.blockdata.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/**
 * One kind of network (item pipes, energy cables, mana relays): how its shared state is built and how the
 * whole network advances in one tick.
 *
 * <p>Nodes of a network never tick. The network ticks once per call no matter how many nodes it has, so
 * running cost follows the number of networks and what their {@link Ticker} touches (usually endpoints),
 * not the number of pipe blocks.
 *
 * @param <S> per-network state, e.g. a buffer or round-robin cursor
 */
public final class BlockNetworkType<S> {
    /** Returned from {@link Ticker#tick} to stop ticking until the network is woken. */
    public static final int SLEEP = -1;

    private final ResourceLocation id;
    private final StateFactory<S> stateFactory;
    private final Ticker<S> ticker;

    private BlockNetworkType(ResourceLocation id, StateFactory<S> stateFactory, Ticker<S> ticker) {
        this.id = id;
        this.stateFactory = stateFactory;
        this.ticker = ticker;
    }

    public static <S> BlockNetworkType<S> create(ResourceLocation id, StateFactory<S> stateFactory, Ticker<S> ticker) {
        return new BlockNetworkType<>(id, stateFactory, ticker);
    }

    public ResourceLocation id() {
        return id;
    }

    S createState(BlockNetwork<S> network, List<S> previous) {
        return stateFactory.create(network, previous);
    }

    int tick(ServerLevel level, BlockNetwork<S> network) {
        return ticker.tick(level, network);
    }

    @Override
    public String toString() {
        return "BlockNetworkType[" + id + "]";
    }

    @FunctionalInterface
    public interface StateFactory<S> {
        /**
         * Builds the state of a freshly assembled network.
         *
         * @param previous states of the networks this one replaces: empty for a brand-new network, several when
         *                 networks merged. On a split, each old state goes to exactly one of the resulting
         *                 networks, so stored resources are never duplicated
         */
        S create(BlockNetwork<S> network, List<S> previous);
    }

    @FunctionalInterface
    public interface Ticker<S> {
        /** @return ticks until the next call (values below 1 run next tick), or {@link #SLEEP} */
        int tick(ServerLevel level, BlockNetwork<S> network);
    }
}

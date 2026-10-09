package dev.elifian.chaoslib.common.api.blockdata.network;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.Collections;
import java.util.List;
import java.util.function.LongConsumer;

/**
 * One connected set of {@link BlockNetworkNode} blocks of the same {@link BlockNetworkType}.
 *
 * <p>Built by the engine when nodes are placed, broken or loaded, and rebuilt only when the topology around
 * it changes. The instance is replaced on every rebuild: code must not keep it across ticks, and
 * {@link #isValid()} turns false once it is replaced.
 *
 * @param <S> the network state created by {@link BlockNetworkType.StateFactory}
 */
public final class BlockNetwork<S> {
    /** A non-node block a node connects to; {@code side} is the face of {@code pos} that touches the node. */
    public record Endpoint(BlockPos pos, Direction side, BlockPos node) {
    }

    private final ServerLevel level;
    private final BlockNetworkType<S> type;
    private final LongOpenHashSet nodes;
    private final List<Endpoint> endpoints;
    private final long[] chunks;
    private S state;
    long dueTick;
    boolean awake;
    boolean valid = true;
    private final LongOpenHashSet changedEndpoints = new LongOpenHashSet();

    BlockNetwork(ServerLevel level, BlockNetworkType<S> type, LongOpenHashSet nodes, List<Endpoint> endpoints,
            long[] chunks) {
        this.level = level;
        this.type = type;
        this.nodes = nodes;
        this.endpoints = Collections.unmodifiableList(endpoints);
        this.chunks = chunks;
    }

    void initState(List<S> previous) {
        this.state = type.createState(this, previous);
    }

    public BlockNetworkType<S> type() {
        return type;
    }

    public ServerLevel level() {
        return level;
    }

    /** Node positions as {@link BlockPos#asLong}. */
    public LongSet nodes() {
        return LongSets.unmodifiable(nodes);
    }

    public List<Endpoint> endpoints() {
        return endpoints;
    }

    public S state() {
        return state;
    }

    public boolean isValid() {
        return valid;
    }

    /** Runs this network next tick even if its ticker returned {@link BlockNetworkType#SLEEP}. */
    public void wake() {
        if (valid) {
            BlockNetworks.of(level).wake(this);
        }
    }

    /**
     * Hands every endpoint position whose contents changed since the last call to {@code action}, then forgets
     * them. Lets a network keep per-endpoint caches (what a container holds, how full it is) and refresh only
     * what actually changed instead of rescanning every endpoint each tick.
     */
    public void drainChangedEndpoints(LongConsumer action) {
        if (changedEndpoints.isEmpty()) {
            return;
        }
        LongIterator iterator = changedEndpoints.iterator();
        while (iterator.hasNext()) {
            action.accept(iterator.nextLong());
        }
        changedEndpoints.clear();
    }

    void endpointChanged(long pos) {
        changedEndpoints.add(pos);
    }

    long[] chunks() {
        return chunks;
    }

    int tick() {
        return type.tick(level, this);
    }

    LongOpenHashSet nodeSet() {
        return nodes;
    }
}

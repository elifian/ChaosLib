package dev.elifian.chaoslib.common.api.blockdata.network;

import dev.elifian.chaoslib.common.api.ChaosApi;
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
 * Connected {@link BlockNetworkNode} blocks of one {@link BlockNetworkType}, rebuilt when the topology changes.
 * A rebuild replaces the instance, so do not keep it across ticks; {@link #isValid()} turns false once replaced.
 */
@ChaosApi.Since("2.2.0")
public final class BlockNetwork<S> {
    /** Non-node block a node connects to; side is the face of pos that touches the node. */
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

    /** Endpoints whose contents changed since the last call, so per-endpoint caches refresh only what changed. */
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

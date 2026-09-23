package dev.elifian.chaoslib.api.blockdata.network;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.blockdata.BlockData;
import dev.elifian.chaoslib.api.blockdata.DataKey;
import dev.elifian.chaoslib.engine.hook.BlockNetworksHolder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-level registry of {@link BlockNetwork}s: tracks which network owns each node, rebuilds networks when
 * their topology changes and ticks the awake ones.
 *
 * <p>Costs: a tick visits only awake networks; a block change costs up to seven hash lookups; a rebuild walks
 * only the affected components. Node positions are persisted as a {@link BlockData} flag, so networks are
 * rediscovered after a restart once their chunks load, without scanning chunks. Network state itself is not
 * persisted: a type that must keep it across restarts stores its share in node {@link BlockData}.
 */
public final class BlockNetworks {
    /** Marks node positions so they can be rediscovered after a restart. */
    public static final DataKey<Boolean> NODE = DataKey.denseBoolean(ChaosLib.id("network_node"), false);

    private static final int PENDING_RETRY_TICKS = 20;
    private static final int UNLOADED_RETRY_TICKS = 20;

    private final ServerLevel level;
    private final Long2ObjectOpenHashMap<BlockNetwork<?>> byNode = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet dirty = new LongOpenHashSet();
    /** Nodes whose discovery stopped at an unloaded chunk, keyed by that chunk. */
    private final Long2ObjectOpenHashMap<LongArrayList> pendingByChunk = new Long2ObjectOpenHashMap<>();
    private final ObjectArrayList<BlockNetwork<?>> awake = new ObjectArrayList<>();

    private BlockNetworks(ServerLevel level) {
        this.level = level;
    }

    /** A saved node came into memory with its chunk; its network is rebuilt on the next tick. */
    public void onNodeLoaded(long node) {
        if (!byNode.containsKey(node)) {
            dirty.add(node);
        }
    }

    /** Forces class loading so {@link #NODE} is registered before block data is read from disk. */
    public static void bootstrap() {
    }

    public static BlockNetworks of(ServerLevel level) {
        BlockNetworksHolder holder = (BlockNetworksHolder) level;
        BlockNetworks networks = holder.chaoslib$blockNetworks();
        if (networks == null) {
            networks = new BlockNetworks(level);
            holder.chaoslib$setBlockNetworks(networks);
        }
        return networks;
    }

    /** The network owning the node at {@code pos}, or {@code null}. */
    @Nullable
    public BlockNetwork<?> networkAt(BlockPos pos) {
        processDirty();
        return byNode.get(pos.asLong());
    }

    /**
     * Engine entry point for every server-side block change that matters to networks: a node placed, broken or
     * re-stated, or any block identity change next to a node (an endpoint appeared or disappeared).
     */
    public void onBlockChanged(BlockPos pos, BlockState state) {
        long key = pos.asLong();
        if (isNode(state)) {
            BlockData.get(level, pos).set(NODE, true);
            dirty.add(key);
        } else if (byNode.containsKey(key)) {
            dirty.add(key);
        }
        for (Direction direction : Direction.values()) {
            long neighbour = BlockPos.offset(key, direction);
            if (byNode.containsKey(neighbour)) {
                dirty.add(neighbour);
            }
        }
    }

    /** Wakes every network with a node next to {@code pos}; called when a container there changed. */
    public void wakeAround(BlockPos pos) {
        long key = pos.asLong();
        for (Direction direction : Direction.values()) {
            BlockNetwork<?> network = byNode.get(BlockPos.offset(key, direction));
            if (network != null) {
                network.endpointChanged(key);
                wake(network);
            }
        }
    }

    void wake(BlockNetwork<?> network) {
        long now = level.getGameTime();
        if (!network.awake) {
            network.awake = true;
            awake.add(network);
        }
        network.dueTick = Math.min(network.dueTick, now + 1);
    }

    /** Advances every due network; called once per level tick. */
    public void tick() {
        long now = level.getGameTime();
        if (now % PENDING_RETRY_TICKS == 0) {
            promoteLoadedPending();
        }
        processDirty();
        for (int i = 0; i < awake.size(); i++) {
            BlockNetwork<?> network = awake.get(i);
            if (network.dueTick > now) {
                continue;
            }
            if (!chunksTicking(network)) {
                network.dueTick = now + UNLOADED_RETRY_TICKS;
                continue;
            }
            int next = network.tick();
            if (!network.valid) {
                continue;
            }
            if (next < 0) {
                network.awake = false;
                network.dueTick = Long.MAX_VALUE;
                awake.set(i, awake.get(awake.size() - 1));
                awake.remove(awake.size() - 1);
                i--;
            } else {
                network.dueTick = now + Math.max(1, next);
            }
        }
    }

    private boolean chunksTicking(BlockNetwork<?> network) {
        for (long chunk : network.chunks()) {
            if (!level.shouldTickBlocksAt(chunk)) {
                return false;
            }
        }
        return true;
    }

    private void promoteLoadedPending() {
        if (pendingByChunk.isEmpty()) {
            return;
        }
        var iterator = pendingByChunk.long2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            long chunk = entry.getLongKey();
            if (isLoaded(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))) {
                dirty.addAll(entry.getValue());
                iterator.remove();
            }
        }
    }

    private void processDirty() {
        if (dirty.isEmpty()) {
            return;
        }
        LongOpenHashSet seeds = new LongOpenHashSet(dirty);
        dirty.clear();

        // Dissolve every network touching a seed; all its nodes are rediscovered below.
        List<BlockNetwork<?>> dissolved = new ArrayList<>();
        LongIterator seedIterator = new LongArrayList(seeds).iterator();
        while (seedIterator.hasNext()) {
            BlockNetwork<?> network = byNode.get(seedIterator.nextLong());
            if (network != null && network.valid) {
                network.valid = false;
                dissolved.add(network);
                seeds.addAll(network.nodeSet());
            }
        }
        Long2ObjectOpenHashMap<BlockNetwork<?>> previousOwner = new Long2ObjectOpenHashMap<>();
        for (BlockNetwork<?> network : dissolved) {
            LongIterator nodes = network.nodeSet().iterator();
            while (nodes.hasNext()) {
                long node = nodes.nextLong();
                previousOwner.put(node, network);
                byNode.remove(node);
            }
            if (network.awake) {
                network.awake = false;
                awake.remove(network);
            }
        }

        LongIterator iterator = seeds.iterator();
        while (iterator.hasNext()) {
            long seed = iterator.nextLong();
            if (!byNode.containsKey(seed)) {
                discover(seed, previousOwner);
            }
        }
    }

    private void discover(long seed, Long2ObjectOpenHashMap<BlockNetwork<?>> previousOwner) {
        int seedX = BlockPos.getX(seed);
        int seedZ = BlockPos.getZ(seed);
        if (!isLoaded(SectionPos.blockToSectionCoord(seedX), SectionPos.blockToSectionCoord(seedZ))) {
            pend(ChunkPos.asLong(SectionPos.blockToSectionCoord(seedX), SectionPos.blockToSectionCoord(seedZ)), seed);
            return;
        }
        BlockPos seedPos = BlockPos.of(seed);
        BlockState seedState = level.getBlockState(seedPos);
        BlockNetworkType<?> type = typeOf(seedState);
        if (type == null) {
            BlockData.get(level, seedPos).remove(NODE);
            return;
        }
        build(type, seed, previousOwner);
    }

    private <S> void build(BlockNetworkType<S> type, long seed, Long2ObjectOpenHashMap<BlockNetwork<?>> previousOwner) {
        LongOpenHashSet nodes = new LongOpenHashSet();
        LongOpenHashSet chunks = new LongOpenHashSet();
        List<BlockNetwork.Endpoint> endpoints = new ArrayList<>();
        LongArrayList queue = new LongArrayList();
        nodes.add(seed);
        queue.add(seed);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int head = 0; head < queue.size(); head++) {
            long node = queue.getLong(head);
            BlockPos nodePos = BlockPos.of(node);
            chunks.add(ChunkPos.asLong(nodePos));
            BlockState nodeState = level.getBlockState(nodePos);
            BlockNetworkNode nodeBlock = (BlockNetworkNode) nodeState.getBlock();
            for (Direction direction : Direction.values()) {
                if (!nodeBlock.connects(nodeState, direction)) {
                    continue;
                }
                cursor.setWithOffset(nodePos, direction);
                long neighbour = cursor.asLong();
                if (nodes.contains(neighbour)) {
                    continue;
                }
                int chunkX = SectionPos.blockToSectionCoord(cursor.getX());
                int chunkZ = SectionPos.blockToSectionCoord(cursor.getZ());
                if (!isLoaded(chunkX, chunkZ)) {
                    pend(ChunkPos.asLong(chunkX, chunkZ), node);
                    continue;
                }
                BlockState neighbourState = level.getBlockState(cursor);
                if (typeOf(neighbourState) == type
                        && ((BlockNetworkNode) neighbourState.getBlock()).connects(neighbourState, direction.getOpposite())) {
                    nodes.add(neighbour);
                    queue.add(neighbour);
                } else if (!neighbourState.isAir()) {
                    endpoints.add(new BlockNetwork.Endpoint(cursor.immutable(), direction.getOpposite(), nodePos));
                }
            }
        }

        BlockNetwork<S> network = new BlockNetwork<>(level, type, nodes, endpoints, chunks.toLongArray());
        List<S> previous = new ArrayList<>();
        LongIterator iterator = nodes.iterator();
        while (iterator.hasNext()) {
            long node = iterator.nextLong();
            byNode.put(node, network);
            BlockNetwork<?> owner = previousOwner.remove(node);
            if (owner != null && owner.type() == type) {
                // A dissolved network hands its state to one successor only, so a split never duplicates
                // stored resources; the other halves start from a fresh state.
                @SuppressWarnings("unchecked")
                S state = ((BlockNetwork<S>) owner).state();
                previous.add(state);
                removeOwner(previousOwner, owner);
            }
        }
        network.initState(previous);
        network.dueTick = Long.MAX_VALUE;
        wake(network);
    }

    private static void removeOwner(Long2ObjectOpenHashMap<BlockNetwork<?>> previousOwner, BlockNetwork<?> owner) {
        previousOwner.values().removeIf(candidate -> candidate == owner);
    }

    private void pend(long chunk, long node) {
        pendingByChunk.computeIfAbsent(chunk, ignored -> new LongArrayList()).add(node);
    }

    private boolean isLoaded(int chunkX, int chunkZ) {
        return level.getChunkSource().hasChunk(chunkX, chunkZ);
    }

    private static boolean isNode(BlockState state) {
        return typeOf(state) != null;
    }

    @Nullable
    private static BlockNetworkType<?> typeOf(BlockState state) {
        return state.getBlock() instanceof BlockNetworkNode node ? node.networkType(state) : null;
    }
}

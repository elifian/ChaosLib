package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.block.ChaosWaterlogging;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetwork;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworkNode;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworkType;
import dev.elifian.chaoslib.common.api.particle.ChaosBlockParticles;
import dev.elifian.chaoslib.common.api.particle.ChaosBreakParticleProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
//#if MC < 1.21.1
//$$ import net.minecraft.world.InteractionHand;
//#endif

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Item pipe without a block entity: pipe blocks are {@link BlockNetworkNode}s and never tick. Each connected
 * run of pipes is one {@link BlockNetwork} that ticks as a whole, so a thousand-block pipe between two chests
 * costs one network tick, and a network with nothing to move sleeps until a container next to it changes.
 * Using a pipe with an empty hand toggles {@link #EXTRACT}: such pipes pull items one at a time from touching
 * containers and send each to the nearest container that accepts it, preferring ones that already hold the item.
 */
public class ItemPipeExample extends Block
        implements BlockNetworkNode, ChaosBreakParticleProvider, SimpleWaterloggedBlock {
    private static final ResourceLocation TEXTURE = ChaosLib.id("textures/block/example_item_pipe.png");
    public static final BooleanProperty EXTRACT = BooleanProperty.create("extract");
    public static final EnumProperty<Link> NORTH = EnumProperty.create("north", Link.class);
    public static final EnumProperty<Link> EAST = EnumProperty.create("east", Link.class);
    public static final EnumProperty<Link> SOUTH = EnumProperty.create("south", Link.class);
    public static final EnumProperty<Link> WEST = EnumProperty.create("west", Link.class);
    public static final EnumProperty<Link> UP = EnumProperty.create("up", Link.class);
    public static final EnumProperty<Link> DOWN = EnumProperty.create("down", Link.class);

    /** What a side is attached to; containers get a nozzle while the pipe is extracting. */
    public enum Link implements StringRepresentable {
        NONE, PIPE, CONTAINER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final int TRANSFER_INTERVAL = 2;

    public static final BlockNetworkType<Cursor> NETWORK =
            BlockNetworkType.create(ChaosLib.id("example_item_pipe"), ItemPipeExample::createState,
                    ItemPipeExample::tickNetwork);

    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape[] ARMS = {
            Block.box(5, 0, 5, 11, 5, 11),
            Block.box(5, 11, 5, 11, 16, 11),
            Block.box(5, 5, 0, 11, 11, 5),
            Block.box(5, 5, 11, 11, 11, 16),
            Block.box(0, 5, 5, 5, 11, 11),
            Block.box(11, 5, 5, 16, 11, 11),
    };

    /**
     * Per-network cache, rebuilt with the network on any topology change: routes from each extractor and an index
     * of what every connected container holds. Only containers reported by
     * {@link BlockNetwork#drainChangedEndpoints} (or touched by this pipe) are rescanned, so a transfer never scans
     * every container of a large storage.
     */
    public static final class Cursor {
        private final Map<BlockNetwork.Endpoint, Route> routes = new HashMap<>();
        private final Long2ObjectOpenHashMap<List<ItemStack>> contents = new Long2ObjectOpenHashMap<>();
        private final Map<Item, LongOpenHashSet> holders = new HashMap<>();
        private final LongOpenHashSet stale = new LongOpenHashSet();
    }

    private record Route(List<BlockNetwork.Endpoint> ordered, Long2IntOpenHashMap rankByPos,
            Long2ObjectOpenHashMap<BlockNetwork.Endpoint> nearestByPos) {
    }

    public ItemPipeExample(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(EXTRACT, false)
                .setValue(NORTH, Link.NONE).setValue(EAST, Link.NONE).setValue(SOUTH, Link.NONE)
                .setValue(WEST, Link.NONE).setValue(UP, Link.NONE).setValue(DOWN, Link.NONE)
                .setValue(ChaosWaterlogging.WATERLOGGED, false));
    }

    @Override
    public @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos) {
        return ChaosBlockParticles.breakTexture(TEXTURE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(EXTRACT, NORTH, EAST, SOUTH, WEST, UP, DOWN, ChaosWaterlogging.WATERLOGGED);
    }

    @Override
    public @Nullable BlockNetworkType<?> networkType(BlockState state) {
        return NETWORK;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.values()) {
            BlockPos neighbourPos = context.getClickedPos().relative(direction);
            state = state.setValue(property(direction), linksTo(context.getLevel().getBlockState(neighbourPos)));
        }
        return ChaosWaterlogging.placementState(state, context);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return ChaosWaterlogging.fluidState(state);
    }

    @Override
    public BlockState updateShape(
            BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos,
                    BlockPos neighborPos
    ) {
        ChaosWaterlogging.scheduleFlow(state, level, pos);
        return state.setValue(property(direction), linksTo(neighborState));
    }

    @Override
    //#if MC >= 1.21.1
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    //#else
    //$$ public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    //#endif
        VoxelShape shape = CORE;
        for (Direction direction : Direction.values()) {
            if (state.getValue(property(direction)) != Link.NONE) {
                shape = Shapes.or(shape, ARMS[direction.ordinal()]);
            }
        }
        return shape;
    }

    @Override
    //#if MC >= 1.21.1
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
    //#else
    //$$ public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            //$$ BlockHitResult hit) {
    //#endif
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(EXTRACT), Block.UPDATE_ALL);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static Link linksTo(BlockState neighbour) {
        Block block = neighbour.getBlock();
        if (block instanceof ItemPipeExample) {
            return Link.PIPE;
        }
        return block instanceof WorldlyContainerHolder || neighbour.hasBlockEntity() ? Link.CONTAINER : Link.NONE;
    }

    private static EnumProperty<Link> property(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    private static Cursor createState(BlockNetwork<Cursor> network, List<Cursor> previous) {
        Cursor cursor = new Cursor();
        for (BlockNetwork.Endpoint endpoint : network.endpoints()) {
            cursor.stale.add(endpoint.pos().asLong());
        }
        return cursor;
    }

    private static int tickNetwork(ServerLevel level, BlockNetwork<Cursor> network) {
        List<BlockNetwork.Endpoint> sources = new ArrayList<>();
        List<BlockNetwork.Endpoint> destinations = new ArrayList<>();
        for (BlockNetwork.Endpoint endpoint : network.endpoints()) {
            boolean extracting = level.getBlockState(endpoint.node()).getOptionalValue(EXTRACT).orElse(false);
            (extracting ? sources : destinations).add(endpoint);
        }
        if (sources.isEmpty() || destinations.isEmpty()) {
            return BlockNetworkType.SLEEP;
        }
        Cursor cursor = network.state();
        network.drainChangedEndpoints(cursor.stale::add);
        refreshStale(level, cursor);
        boolean moved = false;
        for (BlockNetwork.Endpoint source : sources) {
            Container from = HopperBlockEntity.getContainerAt(level, source.pos());
            if (from != null) {
                List<BlockNetwork.Endpoint> targets = new ArrayList<>(destinations.size());
                for (BlockNetwork.Endpoint destination : destinations) {
                    if (!destination.pos().equals(source.pos())) {
                        targets.add(destination);
                    }
                }
                moved |= transferOne(level, cursor, from, source, route(network, source), targets);
            }
        }
        return moved ? TRANSFER_INTERVAL : BlockNetworkType.SLEEP;
    }

    private static boolean transferOne(ServerLevel level, Cursor cursor, Container from, BlockNetwork.Endpoint source,
            Route route, List<BlockNetwork.Endpoint> destinations) {
        for (int slot : extractableSlots(from, source.side())) {
            ItemStack stack = from.getItem(slot);
            if (stack.isEmpty()
                    || (from instanceof WorldlyContainer worldly && !worldly.canTakeItemThroughFace(slot, stack,
                            source.side()))) {
                continue;
            }
            BlockNetwork.Endpoint target = insertIntoHolders(level, cursor, from, slot, stack, route, destinations);
            if (target == null) {
                for (BlockNetwork.Endpoint destination : route.ordered()) {
                    if (destinations.contains(destination) && insert(level, from, slot, stack, destination)) {
                        target = destination;
                        break;
                    }
                }
            }
            if (target != null) {
                cursor.stale.add(target.pos().asLong());
                cursor.stale.add(source.pos().asLong());
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static BlockNetwork.Endpoint insertIntoHolders(ServerLevel level, Cursor cursor, Container from, int slot,
            ItemStack stack, Route route, List<BlockNetwork.Endpoint> destinations) {
        LongOpenHashSet holding = cursor.holders.get(stack.getItem());
        if (holding == null) {
            return null;
        }
        LongArrayList candidates = new LongArrayList();
        LongIterator iterator = holding.iterator();
        while (iterator.hasNext()) {
            long pos = iterator.nextLong();
            if (route.rankByPos().containsKey(pos) && holdsSame(cursor.contents.get(pos), stack)) {
                candidates.add(pos);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        for (BlockNetwork.Endpoint destination : route.ordered()) {
            if (candidates.contains(destination.pos().asLong()) && destinations.contains(destination)
                    && insert(level, from, slot, stack, destination)) {
                return destination;
            }
        }
        return null;
    }

    private static boolean insert(ServerLevel level, Container from, int slot, ItemStack stack,
            BlockNetwork.Endpoint destination) {
        Container to = HopperBlockEntity.getContainerAt(level, destination.pos());
        if (to == null) {
            return false;
        }
        ItemStack rest = HopperBlockEntity.addItem(from, to, stack.copyWithCount(1), destination.side());
        if (!rest.isEmpty()) {
            return false;
        }
        from.removeItem(slot, 1);
        from.setChanged();
        return true;
    }

    private static void refreshStale(ServerLevel level, Cursor cursor) {
        LongIterator iterator = cursor.stale.iterator();
        while (iterator.hasNext()) {
            long pos = iterator.nextLong();
            List<ItemStack> previous = cursor.contents.remove(pos);
            if (previous != null) {
                for (ItemStack template : previous) {
                    LongOpenHashSet holding = cursor.holders.get(template.getItem());
                    if (holding != null && holding.remove(pos) && holding.isEmpty()) {
                        cursor.holders.remove(template.getItem());
                    }
                }
            }
            Container container = HopperBlockEntity.getContainerAt(level, BlockPos.of(pos));
            if (container == null) {
                continue;
            }
            List<ItemStack> templates = new ArrayList<>();
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack stack = container.getItem(i);
                if (!stack.isEmpty() && !holdsSame(templates, stack)) {
                    templates.add(stack.copyWithCount(1));
                    cursor.holders.computeIfAbsent(stack.getItem(), ignored -> new LongOpenHashSet()).add(pos);
                }
            }
            if (!templates.isEmpty()) {
                cursor.contents.put(pos, templates);
            }
        }
        cursor.stale.clear();
    }

    private static boolean holdsSame(@Nullable List<ItemStack> templates, ItemStack stack) {
        if (templates == null) {
            return false;
        }
        for (ItemStack template : templates) {
            //#if MC >= 1.21.1
            if (ItemStack.isSameItemSameComponents(template, stack)) {
            //#else
            //$$ if (ItemStack.isSameItemSameTags(template, stack)) {
            //#endif
                return true;
            }
        }
        return false;
    }

    private static Route route(BlockNetwork<Cursor> network, BlockNetwork.Endpoint source) {
        return network.state().routes.computeIfAbsent(source, ignored -> {
            LongSet nodes = network.nodes();
            Long2IntOpenHashMap distance = new Long2IntOpenHashMap();
            LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
            long start = source.node().asLong();
            distance.put(start, 0);
            queue.enqueue(start);
            while (!queue.isEmpty()) {
                long node = queue.dequeueLong();
                int next = distance.get(node) + 1;
                for (Direction direction : Direction.values()) {
                    long neighbour = BlockPos.offset(node, direction);
                    if (nodes.contains(neighbour) && !distance.containsKey(neighbour)) {
                        distance.put(neighbour, next);
                        queue.enqueue(neighbour);
                    }
                }
            }
            List<BlockNetwork.Endpoint> ordered = new ArrayList<>();
            for (BlockNetwork.Endpoint endpoint : network.endpoints()) {
                if (!endpoint.pos().equals(source.pos()) && distance.containsKey(endpoint.node().asLong())) {
                    ordered.add(endpoint);
                }
            }
            ordered.sort(Comparator.comparingInt(endpoint -> distance.get(endpoint.node().asLong())));
            Long2IntOpenHashMap rankByPos = new Long2IntOpenHashMap();
            Long2ObjectOpenHashMap<BlockNetwork.Endpoint> nearestByPos = new Long2ObjectOpenHashMap<>();
            for (int rank = 0; rank < ordered.size(); rank++) {
                long pos = ordered.get(rank).pos().asLong();
                if (!rankByPos.containsKey(pos)) {
                    rankByPos.put(pos, rank);
                    nearestByPos.put(pos, ordered.get(rank));
                }
            }
            return new Route(ordered, rankByPos, nearestByPos);
        });
    }

    private static int[] extractableSlots(Container container, Direction side) {
        if (container instanceof WorldlyContainer worldly) {
            return worldly.getSlotsForFace(side);
        }
        int[] slots = new int[container.getContainerSize()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i;
        }
        return slots;
    }
}

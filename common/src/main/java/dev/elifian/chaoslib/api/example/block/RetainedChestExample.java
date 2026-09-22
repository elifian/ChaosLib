package dev.elifian.chaoslib.api.example.block;

import com.mojang.serialization.Codec;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.blockdata.DataKey;
import dev.elifian.chaoslib.api.blockdata.BlockData;
import dev.elifian.chaoslib.engine.ChaosEngine;
import dev.elifian.chaoslib.engine.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlock;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoubleBlockCombiner;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.IntStream;

/**
 * Reference 27-slot chest that has no {@code BlockEntity}: its contents live entirely in
 * {@link BlockData}, so a chunk full of them costs nothing to load, tick, or keep resident beyond the bytes
 * of the slots that are actually non-empty - proving that {@code BlockData} is enough to back an ordinary
 * interactive inventory block, not just cosmetic state.
 *
 * <p><b>Known simplification (not a limitation of {@code BlockData} itself):</b> slots store only an item id
 * and a stack count, not full {@code ItemStack} NBT/components (enchantments, custom names, etc. are dropped).
 * A production chest would instead register a {@link DataKey#sparse} keyed by {@code ItemStack}'s own codec;
 * that codec's on-disk shape changed incompatibly between the 1.20.1 and 1.21.1 item-component rewrite, which
 * would have made this example require two entirely different encodings for no benefit to the point being
 * demonstrated here.
 *
 * <p><b>Known limitation (of vanilla, not of this design):</b> hoppers only ever look for a {@code Container}
 * on an actual {@code BlockEntity} (or entity) at a position - there is no vanilla mechanism for a hopper to
 * pull from a plain {@code Block}. Player interaction (this class) and NeoForge/Fabric capability-based item
 * transfer (registered per-block, no {@code BlockEntity} required - see {@code BlockCapabilityCache} /
 * {@code BlockApiLookup}) both work without one; vanilla hopper automation specifically would not, and is out
 * of scope for this example.
 *
 * <p>Sneak-placing against an existing single chest of matching facing merges the two into a double chest
 * (54 slots), mirroring {@code ChestBlock}/{@code DoubleBlockCombiner}: each half stays independently backed
 * by its own position's {@link BlockData}, and {@link net.minecraft.world.CompoundContainer} is the same
 * merge mechanism vanilla uses for its two independent {@code ChestBlockEntity} halves. Rendering uses one
 * retained GPU instance for a single chest and one wider retained instance for a double chest; the second
 * half is visually suppressed, so the pair has one continuous lid and one lock rather than two overlapping
 * single-chest models.
 */
public class RetainedChestExample extends Block implements ChaosRetainedBlock {
    private static final int SLOTS = 27;
    private static final int EMPTY_ITEM_ID = -1;
    private static final int OPEN_EVENT = 1;
    private static final float LID_TRANSITION_SECONDS = 10.0f / 20.0f;

    private static final ResourceLocation SINGLE_MODEL =
            ChaosLib.id("geo/example_retained_chest.geo.json");
    private static final ResourceLocation LEFT_MODEL =
            ChaosLib.id("geo/example_retained_chest_left.geo.json");
    private static final ResourceLocation RIGHT_MODEL =
            ChaosLib.id("geo/example_retained_chest_right.geo.json");
    private static final ResourceLocation TEXTURE =
            ChaosLib.id("textures/block/example_retained_chest.png");
    private static final ResourceLocation LEFT_TEXTURE =
            ChaosLib.id("textures/block/example_retained_chest_left.png");
    private static final ResourceLocation RIGHT_TEXTURE =
            ChaosLib.id("textures/block/example_retained_chest_right.png");
    private static final ResourceLocation ANIMATION =
            ChaosLib.id("animations/example_retained_chest.animation.json");
    private static final String LID_CLIP = "animation.example_retained_chest.lid";
    private static final ChaosRetainedAppearance SINGLE_APPEARANCE = ChaosRetainedAppearance.triggered(
            SINGLE_MODEL, TEXTURE, ANIMATION, LID_CLIP, LID_TRANSITION_SECONDS, 1.25f);
    // Each half gets its own baked texture (stretched into one continuous double-wide face) instead of
    // both reusing TEXTURE, so the pair reads as one double chest rather than two glued-together singles.
    private static final ChaosRetainedAppearance LEFT_APPEARANCE = ChaosRetainedAppearance.triggered(
            LEFT_MODEL, LEFT_TEXTURE, ANIMATION, LID_CLIP, LID_TRANSITION_SECONDS, 1.25f);
    private static final ChaosRetainedAppearance RIGHT_APPEARANCE = ChaosRetainedAppearance.triggered(
            RIGHT_MODEL, RIGHT_TEXTURE, ANIMATION, LID_CLIP, LID_TRANSITION_SECONDS, 1.25f);

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<ChestType> TYPE = BlockStateProperties.CHEST_TYPE;

    /**
     * Single-chest footprint, identical to vanilla's {@code ChestBlock.AABB}. {@link #getShape} must match
     * it: a full-cube shape here would make neighbor face culling and the hitbox both disagree with the
     * smaller baked model.
     */
    private static final VoxelShape SHAPE_SINGLE = Block.box(1.0, 0.0, 1.0, 15.0, 14.0, 15.0);

    /** Double-chest footprints, identical to vanilla's {@code ChestBlock.NORTH_AABB}/etc. */
    private static final VoxelShape SHAPE_NORTH = Block.box(1.0, 0.0, 0.0, 15.0, 14.0, 15.0);
    private static final VoxelShape SHAPE_SOUTH = Block.box(1.0, 0.0, 1.0, 15.0, 14.0, 16.0);
    private static final VoxelShape SHAPE_WEST = Block.box(0.0, 0.0, 1.0, 15.0, 14.0, 15.0);
    private static final VoxelShape SHAPE_EAST = Block.box(1.0, 0.0, 1.0, 16.0, 14.0, 15.0);

    private static final Codec<int[]> INT_ARRAY_CODEC = Codec.INT_STREAM.xmap(IntStream::toArray, Arrays::stream);

    private static final DataKey<int[]> ITEM_IDS = DataKey.sparse(
            ChaosLib.id("example_retained_chest_item_ids"), INT_ARRAY_CODEC, new int[0]
    );
    private static final DataKey<int[]> COUNTS = DataKey.sparse(
            ChaosLib.id("example_retained_chest_counts"), INT_ARRAY_CODEC, new int[0]
    );

    /**
     * Transient viewer count per position, mirroring vanilla's {@code ContainerOpenersCounter} without a
     * {@code BlockEntity}: only open chests have an entry.
     */
    private static final Map<ServerLevel, Long2IntOpenHashMap> OPEN_VIEWERS = new WeakHashMap<>();

    /**
     * Client-only: which position's click is the current candidate owner of the local player's next
     * menu-open. Scopes {@link ChaosEngine#isLocalPlayerMenuOpen()} - a global "is any menu open" signal -
     * down to "is it specifically this chest's own menu", so opening an unrelated container (another
     * chest, a furnace, ...) never replays this chest's lid animation.
     */
    private static BlockPos pendingOpenPos;

    private static boolean isOwnMenuOpen(BlockPos pos) {
        if (!ChaosEngine.isLocalPlayerMenuOpen()) {
            if (pos.equals(pendingOpenPos)) {
                pendingOpenPos = null;
            }
            return false;
        }
        return pos.equals(pendingOpenPos);
    }

    public RetainedChestExample(Properties properties) {
        super(properties);
        registerDefaultState(getStateDefinition().any()
                .setValue(FACING, Direction.NORTH)
                .setValue(TYPE, ChestType.SINGLE)
                .setValue(BlockStateProperties.OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TYPE, BlockStateProperties.OPEN);
    }

    @Override
    //#if MC >= 1.21.1
    protected RenderShape getRenderShape(BlockState state) {
    //#else
    //$$ public RenderShape getRenderShape(BlockState state) {
    //#endif
        return RenderShape.INVISIBLE;
    }

    /**
     * Broadcasts the open/close cycle the instant the server flushes it - unlike the OPEN block-state
     * change, which travels a slower, batched channel. Covers bystanders; the clicking player is already
     * covered by the client prediction in {@link #useWithoutItem}.
     */
    @Override
    //#if MC >= 1.21.1
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
    //#else
    //$$ public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
    //#endif
        if (id == OPEN_EVENT) {
            predictAnimation(level, pos, param != 0 ? 1.0f : 0.0f);
            return true;
        }
        return super.triggerEvent(state, level, pos, id, param);
    }

    @Override
    public @Nullable ChaosRetainedAppearance getAppearance(BlockState state) {
        return switch (state.getValue(TYPE)) {
            case SINGLE -> SINGLE_APPEARANCE;
            case LEFT -> RIGHT_APPEARANCE;
            case RIGHT -> LEFT_APPEARANCE;
        };
    }

    @Override
    public int getYawSteps(BlockState state) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> 2;
            case WEST -> 1;
            case EAST -> 3;
            default -> 0;
        };
    }

    /**
     * Both halves of a double chest animate as one lid: the other half always replays this exact trigger
     * rather than waiting for its own {@code OPEN} block-state update, which isn't guaranteed to land
     * client-side in the same frame.
     */
    @Override
    public BlockPos[] getMultiblockPartnerOffsets(BlockState state) {
        if (state.getValue(TYPE) == ChestType.SINGLE) {
            return NO_PARTNERS;
        }
        return new BlockPos[]{BlockPos.ZERO.relative(getConnectedDirection(state))};
    }

    @Override
    public float getAnimationCycle(BlockState state) {
        return state.getValue(BlockStateProperties.OPEN) ? 1.0f : 0.0f;
    }

    @Override
    //#if MC >= 1.21.1
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    //#else
    //$$ public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    //#endif
        if (state.getValue(TYPE) == ChestType.SINGLE) {
            return SHAPE_SINGLE;
        }
        return switch (getConnectedDirection(state)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
    }

    /**
     * Mirrors {@code ChestBlock.getStateForPlacement}: sneak-placing against an existing single chest with a
     * matching facing pairs the two into a double chest.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        ChestType chestType = ChestType.SINGLE;
        Direction direction = context.getHorizontalDirection().getOpposite();
        boolean secondaryUse = context.isSecondaryUseActive();
        Direction clickedFace = context.getClickedFace();
        if (clickedFace.getAxis().isHorizontal() && secondaryUse) {
            Direction candidate = candidatePartnerFacing(context, clickedFace.getOpposite());
            if (candidate != null && candidate.getAxis() != clickedFace.getAxis()) {
                direction = candidate;
                chestType = candidate.getCounterClockWise() == clickedFace.getOpposite() ? ChestType.RIGHT : ChestType.LEFT;
            }
        }
        if (chestType == ChestType.SINGLE && !secondaryUse) {
            if (direction == candidatePartnerFacing(context, direction.getClockWise())) {
                chestType = ChestType.LEFT;
            } else if (direction == candidatePartnerFacing(context, direction.getCounterClockWise())) {
                chestType = ChestType.RIGHT;
            }
        }
        return defaultBlockState()
                .setValue(FACING, direction)
                .setValue(TYPE, chestType)
                .setValue(BlockStateProperties.OPEN, false);
    }

    @Nullable
    private Direction candidatePartnerFacing(BlockPlaceContext context, Direction direction) {
        BlockState neighborState = context.getLevel().getBlockState(context.getClickedPos().relative(direction));
        return neighborState.is(this) && neighborState.getValue(TYPE) == ChestType.SINGLE
                ? neighborState.getValue(FACING)
                : null;
    }

    /** Mirrors {@code ChestBlock.updateShape}: keeps {@link #TYPE} in sync as neighbors are placed/removed. */
    @Override
    public BlockState updateShape(
            BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos
    ) {
        if (neighborState.is(this) && direction.getAxis().isHorizontal()) {
            ChestType neighborType = neighborState.getValue(TYPE);
            if (state.getValue(TYPE) == ChestType.SINGLE
                    && neighborType != ChestType.SINGLE
                    && state.getValue(FACING) == neighborState.getValue(FACING)
                    && getConnectedDirection(neighborState) == direction.getOpposite()) {
                return state.setValue(TYPE, neighborType.getOpposite());
            }
        } else if (getConnectedDirection(state) == direction) {
            return state.setValue(TYPE, ChestType.SINGLE);
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    private static Direction getConnectedDirection(BlockState state) {
        Direction direction = state.getValue(FACING);
        return state.getValue(TYPE) == ChestType.LEFT ? direction.getClockWise() : direction.getCounterClockWise();
    }

    private static DoubleBlockCombiner.BlockType getBlockType(BlockState state) {
        ChestType type = state.getValue(TYPE);
        if (type == ChestType.SINGLE) {
            return DoubleBlockCombiner.BlockType.SINGLE;
        }
        return type == ChestType.RIGHT ? DoubleBlockCombiner.BlockType.FIRST : DoubleBlockCombiner.BlockType.SECOND;
    }

    /**
     * Finds this chest's merge partner, if any - the position-based analogue of {@code ChestBlock.combine}.
     * There is no {@code BlockEntity} to hand the combiner, so it carries {@code BlockPos} instead.
     */
    private DoubleBlockCombiner.NeighborCombineResult<BlockPos> combine(BlockState state, LevelAccessor level, BlockPos pos) {
        DoubleBlockCombiner.BlockType blockType = getBlockType(state);
        if (blockType == DoubleBlockCombiner.BlockType.SINGLE) {
            return new DoubleBlockCombiner.NeighborCombineResult.Single<>(pos);
        }
        BlockPos neighborPos = pos.relative(getConnectedDirection(state));
        BlockState neighborState = level.getBlockState(neighborPos);
        if (neighborState.is(this)) {
            DoubleBlockCombiner.BlockType neighborType = getBlockType(neighborState);
            if (neighborType != DoubleBlockCombiner.BlockType.SINGLE
                    && neighborType != blockType
                    && neighborState.getValue(FACING) == state.getValue(FACING)) {
                boolean thisIsFirst = blockType == DoubleBlockCombiner.BlockType.FIRST;
                BlockPos first = thisIsFirst ? pos : neighborPos;
                BlockPos second = thisIsFirst ? neighborPos : pos;
                return new DoubleBlockCombiner.NeighborCombineResult.Double<>(first, second);
            }
        }
        return new DoubleBlockCombiner.NeighborCombineResult.Single<>(pos);
    }

    private static Container containerAt(ServerLevel level, BlockPos pos) {
        return new RetainedChestContainer(level, pos);
    }

    /** Tracks viewers without a {@code BlockEntity}; multiple simultaneous viewers keep the lid open. */
    private static void changeOpenViewers(ServerLevel level, BlockPos pos, int delta) {
        Long2IntOpenHashMap counts = OPEN_VIEWERS.computeIfAbsent(level, ignored -> {
            Long2IntOpenHashMap map = new Long2IntOpenHashMap();
            map.defaultReturnValue(0);
            return map;
        });
        long key = pos.asLong();
        int previous = counts.get(key);
        int next = previous + delta;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RetainedChestExample)) {
            return;
        }
        if (next <= 0) {
            counts.remove(key);
            if (previous > 0) {
                level.setBlock(pos, state.setValue(BlockStateProperties.OPEN, false), Block.UPDATE_CLIENTS);
                level.blockEvent(pos, state.getBlock(), OPEN_EVENT, 0);
                level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
            }
        } else {
            counts.put(key, next);
            if (previous == 0) {
                level.setBlock(pos, state.setValue(BlockStateProperties.OPEN, true), Block.UPDATE_CLIENTS);
                level.blockEvent(pos, state.getBlock(), OPEN_EVENT, 1);
                level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
            }
        }
    }


    @Override
    //#if MC >= 1.21.1
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    //#else
    //$$ public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
    //#endif
        if (level instanceof ServerLevel serverLevel) {
            DoubleBlockCombiner.NeighborCombineResult<BlockPos> combined = combine(state, serverLevel, pos.immutable());
            boolean isDouble = combined.apply(new DoubleBlockCombiner.Combiner<BlockPos, Boolean>() {
                public Boolean acceptDouble(BlockPos first, BlockPos second) {
                    return true;
                }

                public Boolean acceptSingle(BlockPos single) {
                    return false;
                }

                public Boolean acceptNone() {
                    return false;
                }
            });
            player.openMenu(new SimpleMenuProvider(
                    (containerId, inventory, menuPlayer) -> combined.apply(new DoubleBlockCombiner.Combiner<BlockPos, AbstractContainerMenu>() {
                        public AbstractContainerMenu acceptDouble(BlockPos first, BlockPos second) {
                            return ChestMenu.sixRows(containerId, inventory,
                                    new CompoundContainer(containerAt(serverLevel, first), containerAt(serverLevel, second)));
                        }

                        public AbstractContainerMenu acceptSingle(BlockPos single) {
                            return ChestMenu.threeRows(containerId, inventory, containerAt(serverLevel, single));
                        }

                        public AbstractContainerMenu acceptNone() {
                            return null;
                        }
                    }),
                    Component.translatable(isDouble
                            ? "container.chaoslib.example_retained_chest_double"
                            : "container.chaoslib.example_retained_chest")
            ));
        } else if (level.isClientSide()) {
            // Ties the lid to this specific chest's own menu actually being open (via pendingOpenPos),
            // not just to "some menu is open" - the click and the GUI packet aren't guaranteed to land
            // in the same frame, and a bare global menu-open flag would also fire for unrelated menus
            // (any other container, including a neighboring vanilla chest).
            pendingOpenPos = pos.immutable();
            predictAnimationWhile(level, pos, 1.0f, 0.0f, () -> isOwnMenuOpen(pos));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    //#if MC >= 1.21.1
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
    //#else
    //$$ public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
    //#endif
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            Containers.dropContents(level, pos, new RetainedChestContainer(serverLevel, pos.immutable()));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /**
     * On-demand {@link Container} view over one position's {@link BlockData}. Never persisted itself - a new
     * instance is created per menu-open (or per capability lookup, in a full integration); all state lives in
     * {@link #ITEM_IDS}/{@link #COUNTS}, read fully on construction and written back fully on every mutation.
     */
    private static final class RetainedChestContainer implements Container {
        private final ServerLevel level;
        private final BlockPos pos;
        private final int[] itemIds;
        private final int[] counts;

        RetainedChestContainer(ServerLevel level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
            BlockData data = BlockData.get(level, pos);
            this.itemIds = padded(data.get(ITEM_IDS));
            this.counts = padded(data.get(COUNTS));
        }

        @Override
        public void startOpen(Player player) {
            changeOpenViewers(level, pos, 1);
        }

        @Override
        public void stopOpen(Player player) {
            changeOpenViewers(level, pos, -1);
        }

        private static int[] padded(int[] source) {
            int[] result = new int[SLOTS];
            Arrays.fill(result, EMPTY_ITEM_ID);
            System.arraycopy(source, 0, result, 0, Math.min(source.length, SLOTS));
            return result;
        }

        private void writeBack() {
            BlockData data = BlockData.get(level, pos);
            data.set(ITEM_IDS, itemIds);
            data.set(COUNTS, counts);
        }

        private ItemStack stackAt(int slot) {
            if (slot < 0 || slot >= SLOTS || itemIds[slot] == EMPTY_ITEM_ID || counts[slot] <= 0) {
                return ItemStack.EMPTY;
            }
            Item item = BuiltInRegistries.ITEM.byId(itemIds[slot]);
            return new ItemStack(item, counts[slot]);
        }

        @Override
        public int getContainerSize() {
            return SLOTS;
        }

        @Override
        public boolean isEmpty() {
            for (int slot = 0; slot < SLOTS; slot++) {
                if (itemIds[slot] != EMPTY_ITEM_ID && counts[slot] > 0) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return stackAt(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack current = stackAt(slot);
            if (current.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int taken = Math.min(amount, current.getCount());
            ItemStack removed = current.copyWithCount(taken);
            int remaining = current.getCount() - taken;
            if (remaining <= 0) {
                itemIds[slot] = EMPTY_ITEM_ID;
                counts[slot] = 0;
            } else {
                counts[slot] = remaining;
            }
            writeBack();
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack current = stackAt(slot);
            itemIds[slot] = EMPTY_ITEM_ID;
            counts[slot] = 0;
            writeBack();
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot < 0 || slot >= SLOTS) {
                return;
            }
            if (stack.isEmpty()) {
                itemIds[slot] = EMPTY_ITEM_ID;
                counts[slot] = 0;
            } else {
                itemIds[slot] = BuiltInRegistries.ITEM.getId(stack.getItem());
                counts[slot] = Math.min(stack.getCount(), stack.getMaxStackSize());
            }
            writeBack();
        }

        @Override
        public void setChanged() {
            writeBack();
        }

        @Override
        public boolean stillValid(Player player) {
            return level.getBlockState(pos).getBlock() instanceof RetainedChestExample
                    && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
        }

        @Override
        public void clearContent() {
            Arrays.fill(itemIds, EMPTY_ITEM_ID);
            Arrays.fill(counts, 0);
            BlockData.get(level, pos).remove(ITEM_IDS);
            BlockData.get(level, pos).remove(COUNTS);
        }
    }
}

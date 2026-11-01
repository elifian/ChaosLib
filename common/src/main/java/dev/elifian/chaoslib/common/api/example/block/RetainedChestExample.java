package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataContainer;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataContainerBlock;
import dev.elifian.chaoslib.common.api.blockdata.DataKey;
import dev.elifian.chaoslib.common.api.particle.ChaosBlockParticles;
import dev.elifian.chaoslib.common.api.particle.ChaosBreakParticleProvider;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.block.ChaosWaterlogging;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoubleBlockCombiner;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;
//#if MC >= 26.3
//$$ import net.minecraft.util.RandomSource;
//$$ import net.minecraft.world.level.LevelReader;
//$$ import net.minecraft.world.level.ScheduledTickAccess;
//$$ import net.minecraft.world.level.block.state.properties.EnumProperty;
//#else
import net.minecraft.world.level.block.state.properties.DirectionProperty;
//#endif

/**
 * 27-slot chest without a block entity: slots live in block data, so hoppers, droppers and comparators work through
 * {@link BlockDataContainerBlock} and a chunk full of chests costs only the bytes of non-empty slots. Sneak-placing
 * against a single chest with the same facing makes a 54-slot double chest; each half keeps its own data, joined with a
 * CompoundContainer and drawn as one wide model.
 */
public class RetainedChestExample extends Block
        implements ChaosRetainedBlock, BlockDataContainerBlock, ChaosBreakParticleProvider, SimpleWaterloggedBlock {
    private static final int SLOTS = 27;
    private static final int OPEN_EVENT = 1;
    private static final float LID_TRANSITION_SECONDS = 10.0f / 20.0f;

    private static final ResourceLocation SINGLE_MODEL = ChaosLib.id("geo/example_retained_chest.geo.json");
    private static final ResourceLocation LEFT_MODEL = ChaosLib.id("geo/example_retained_chest_left.geo.json");
    private static final ResourceLocation RIGHT_MODEL = ChaosLib.id("geo/example_retained_chest_right.geo.json");
    private static final ResourceLocation TEXTURE = ChaosLib.id("textures/block/example_retained_chest.png");
    private static final ResourceLocation LEFT_TEXTURE = ChaosLib.id("textures/block/example_retained_chest_left.png");
    private static final ResourceLocation RIGHT_TEXTURE = ChaosLib.id("textures/block/example_retained_chest_right.png");
    private static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_retained_chest.animation.json");
    private static final String LID_CLIP = "animation.example_retained_chest.lid";
    private static final ChaosRetainedAppearance SINGLE_APPEARANCE = ChaosRetainedAppearance.triggered(SINGLE_MODEL, TEXTURE, ANIMATION, LID_CLIP, LID_TRANSITION_SECONDS, 1.25f);
    private static final ChaosRetainedAppearance LEFT_APPEARANCE = ChaosRetainedAppearance.triggered(LEFT_MODEL, LEFT_TEXTURE, ANIMATION, LID_CLIP, LID_TRANSITION_SECONDS, 1.25f);
    private static final ChaosRetainedAppearance RIGHT_APPEARANCE = ChaosRetainedAppearance.triggered(RIGHT_MODEL, RIGHT_TEXTURE, ANIMATION, LID_CLIP, LID_TRANSITION_SECONDS, 1.25f);

//#if MC >= 26.3
    //$$ public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
//#else
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
//#endif
    public static final EnumProperty<ChestType> TYPE = BlockStateProperties.CHEST_TYPE;

    private static final VoxelShape SHAPE_SINGLE = Block.box(1.0, 0.0, 1.0, 15.0, 14.0, 15.0);

    private static final VoxelShape SHAPE_NORTH = Block.box(1.0, 0.0, 0.0, 15.0, 14.0, 15.0);
    private static final VoxelShape SHAPE_SOUTH = Block.box(1.0, 0.0, 1.0, 15.0, 14.0, 16.0);
    private static final VoxelShape SHAPE_WEST = Block.box(0.0, 0.0, 1.0, 15.0, 14.0, 15.0);
    private static final VoxelShape SHAPE_EAST = Block.box(1.0, 0.0, 1.0, 16.0, 14.0, 15.0);

    private static final DataKey<CompoundTag> CONTENTS = BlockDataContainer.key(ChaosLib.id("example_retained_chest_contents"));

    private static final Map<ServerLevel, Long2IntOpenHashMap> OPEN_VIEWERS = new WeakHashMap<>();

    private static final BlockDataContainer.Viewers VIEWERS = new BlockDataContainer.Viewers() {
        @Override
        public void opened(ServerLevel level, BlockPos pos, Player player) {
            changeOpenViewers(level, pos, 1);
        }

        @Override
        public void closed(ServerLevel level, BlockPos pos, Player player) {
            changeOpenViewers(level, pos, -1);
        }
    };

    private static BlockPos pendingOpenPos;

    private static boolean isOwnMenuOpen(BlockPos pos) {
        if (!ChaosEngine.isLocalPlayerMenuOpen()) {
            if (pos.equals(pendingOpenPos)) pendingOpenPos = null;
            return false;
        }
        return pos.equals(pendingOpenPos);
    }

    public RetainedChestExample(Properties properties) {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(TYPE, ChestType.SINGLE).setValue(BlockStateProperties.OPEN, false).setValue(ChaosWaterlogging.WATERLOGGED, false));
    }

    @Override
    public @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos) {
        return ChaosBlockParticles.breakTexture(switch (state.getValue(TYPE)) {
            case LEFT -> LEFT_TEXTURE;
            case RIGHT -> RIGHT_TEXTURE;
            default -> TEXTURE;
        });
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TYPE, BlockStateProperties.OPEN, ChaosWaterlogging.WATERLOGGED);
    }

    @Override
    //#if MC >= 1.21.1
    //$$ protected RenderShape getRenderShape(BlockState state) {
    //#else
    public RenderShape getRenderShape(BlockState state) {
    //#endif
        return RenderShape.INVISIBLE;
    }

    @Override
    //#if MC >= 1.21.1
    //$$ protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
    //#else
    public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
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

    /** The other half replays this trigger instead of waiting for its own OPEN update, which may reach the client a frame later. */
    @Override
    public BlockPos[] getMultiblockPartnerOffsets(BlockState state) {
        if (state.getValue(TYPE) == ChestType.SINGLE) return NO_PARTNERS;
        return new BlockPos[]{BlockPos.ZERO.relative(getConnectedDirection(state))};
    }

    @Override
    public float getAnimationCycle(BlockState state) {
        return state.getValue(BlockStateProperties.OPEN) ? 1.0f : 0.0f;
    }

    @Override
    //#if MC >= 1.21.1
    //$$ protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    //#else
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    //#endif
        if (state.getValue(TYPE) == ChestType.SINGLE) return SHAPE_SINGLE;
        return switch (getConnectedDirection(state)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
    }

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
        return ChaosWaterlogging.placementState(defaultBlockState().setValue(FACING, direction).setValue(TYPE, chestType).setValue(BlockStateProperties.OPEN, false), context);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return ChaosWaterlogging.fluidState(state);
    }

    @Nullable
    private Direction candidatePartnerFacing(BlockPlaceContext context, Direction direction) {
        BlockState neighborState = context.getLevel().getBlockState(context.getClickedPos().relative(direction));
        return neighborState.is(this) && neighborState.getValue(TYPE) == ChestType.SINGLE ? neighborState.getValue(FACING) : null;
    }

    @Nullable
    private BlockState connectChestHalves(BlockState state, Direction direction, BlockState neighborState) {
        if (neighborState.is(this) && direction.getAxis().isHorizontal()) {
            ChestType neighborType = neighborState.getValue(TYPE);
            if (state.getValue(TYPE) == ChestType.SINGLE && neighborType != ChestType.SINGLE && state.getValue(FACING) == neighborState.getValue(FACING) && getConnectedDirection(neighborState) == direction.getOpposite()) {
                return state.setValue(TYPE, neighborType.getOpposite());
            }
        } else if (getConnectedDirection(state) == direction) {
            return state.setValue(TYPE, ChestType.SINGLE);
        }
        return null;
    }

    private static Direction getConnectedDirection(BlockState state) {
        Direction direction = state.getValue(FACING);
        return state.getValue(TYPE) == ChestType.LEFT ? direction.getClockWise() : direction.getCounterClockWise();
    }

    private static DoubleBlockCombiner.BlockType getBlockType(BlockState state) {
        ChestType type = state.getValue(TYPE);
        if (type == ChestType.SINGLE) return DoubleBlockCombiner.BlockType.SINGLE;
        return type == ChestType.RIGHT ? DoubleBlockCombiner.BlockType.FIRST : DoubleBlockCombiner.BlockType.SECOND;
    }

    private DoubleBlockCombiner.NeighborCombineResult<BlockPos> combine(BlockState state, LevelAccessor level, BlockPos pos) {
        DoubleBlockCombiner.BlockType blockType = getBlockType(state);
        if (blockType == DoubleBlockCombiner.BlockType.SINGLE) {
            return new DoubleBlockCombiner.NeighborCombineResult.Single<>(pos);
        }
        BlockPos neighborPos = pos.relative(getConnectedDirection(state));
        BlockState neighborState = level.getBlockState(neighborPos);
        if (neighborState.is(this)) {
            DoubleBlockCombiner.BlockType neighborType = getBlockType(neighborState);
            if (neighborType != DoubleBlockCombiner.BlockType.SINGLE && neighborType != blockType && neighborState.getValue(FACING) == state.getValue(FACING)) {
                boolean thisIsFirst = blockType == DoubleBlockCombiner.BlockType.FIRST;
                BlockPos first = thisIsFirst ? pos : neighborPos;
                BlockPos second = thisIsFirst ? neighborPos : pos;
                return new DoubleBlockCombiner.NeighborCombineResult.Double<>(first, second);
            }
        }
        return new DoubleBlockCombiner.NeighborCombineResult.Single<>(pos);
    }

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
        if (!(state.getBlock() instanceof RetainedChestExample)) return;
        if (next <= 0) {
            counts.remove(key);
            if (previous > 0) {
                level.setBlock(pos, state.setValue(BlockStateProperties.OPEN, false), Block.UPDATE_CLIENTS);
                level.blockEvent(pos, state.getBlock(), OPEN_EVENT, 0);
                playLidSound(level, pos, state, SoundEvents.CHEST_CLOSE);
            }
        } else {
            counts.put(key, next);
            if (previous == 0) {
                level.setBlock(pos, state.setValue(BlockStateProperties.OPEN, true), Block.UPDATE_CLIENTS);
                level.blockEvent(pos, state.getBlock(), OPEN_EVENT, 1);
                playLidSound(level, pos, state, SoundEvents.CHEST_OPEN);
            }
        }
    }

    private static void playLidSound(ServerLevel level, BlockPos pos, BlockState state, SoundEvent sound) {
        ChestType type = state.getValue(TYPE);
        if (type == ChestType.LEFT) return;
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        if (type == ChestType.RIGHT) {
            Direction toPartner = getConnectedDirection(state);
            x += toPartner.getStepX() * 0.5;
            z += toPartner.getStepZ() * 0.5;
        }
        level.playSound(null, x, pos.getY() + 0.5, z, sound, SoundSource.BLOCKS, 0.5F, level.getRandom().nextFloat() * 0.1F + 0.9F);
    }

    @Override
    //#if MC >= 1.21.1
    //$$ protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    //#else
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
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
            player.openMenu(new SimpleMenuProvider((containerId, inventory, menuPlayer) -> combined.apply(new DoubleBlockCombiner.Combiner<BlockPos, AbstractContainerMenu>() {
                        public AbstractContainerMenu acceptDouble(BlockPos first, BlockPos second) {
                            return ChestMenu.sixRows(containerId, inventory, new CompoundContainer(containerAt(serverLevel, first), containerAt(serverLevel, second)));
                        }

                        public AbstractContainerMenu acceptSingle(BlockPos single) {
                            return ChestMenu.threeRows(containerId, inventory, containerAt(serverLevel, single));
                        }

                        public AbstractContainerMenu acceptNone() {
                            return null;
                        }
                    }), Component.translatable(isDouble ? "container.chaoslib.example_retained_chest_double" : "container.chaoslib.example_retained_chest")));
        } else if (level.isClientSide()) {
            pendingOpenPos = pos.immutable();
            predictAnimationWhile(level, pos, 1.0f, 0.0f, () -> isOwnMenuOpen(pos));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public DataKey<CompoundTag> containerKey() {
        return CONTENTS;
    }

    @Override
    public int containerSize() {
        return SLOTS;
    }

    @Override
    public BlockDataContainer.Viewers containerViewers() {
        return VIEWERS;
    }

    @Override
    //#if MC >= 1.21.1
    //$$ protected boolean hasAnalogOutputSignal(BlockState state) {
    //#else
    public boolean hasAnalogOutputSignal(BlockState state) {
    //#endif
        return true;
    }

    @Override
//#if MC >= 26.3
    //$$ protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
//#elseif MC >= 1.21.1
    //$$ protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
//#else
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
//#endif
        return analogOutputSignal(level, pos);
    }

//#if MC >= 26.3
    //$$ @Override
    //$$ protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        //$$ ChaosWaterlogging.scheduleFlow(state, level, ticks, pos);
        //$$ BlockState connected = connectChestHalves(state, direction, neighborState);
        //$$ if (connected != null) return connected;
        //$$ return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    //$$ }
//#else
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        ChaosWaterlogging.scheduleFlow(state, level, pos);
        BlockState connected = connectChestHalves(state, direction, neighborState);
        if (connected != null) return connected;
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        //$$ dropContents(level, pos);
        //$$ super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    //$$ }
//#elseif MC >= 1.21.1
    //$$ @Override
    //$$ protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        //$$ if (!state.is(newState.getBlock())) dropContents(level, pos);
        //$$ super.onRemove(state, level, pos, newState, movedByPiston);
    //$$ }
//#else
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) dropContents(level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
//#endif
}

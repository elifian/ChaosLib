package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.particle.ChaosBlockParticles;
import dev.elifian.chaoslib.common.api.particle.ChaosBreakParticleProvider;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.block.ChaosWaterlogging;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlockInteraction;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.3
//$$ import net.minecraft.util.RandomSource;
//#endif
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.LevelReader;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.world.level.ScheduledTickAccess;
//#endif
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.block.state.properties.EnumProperty;
//#else
import net.minecraft.world.level.block.state.properties.DirectionProperty;
//#endif
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Animated retained block: chaoslib:example_retained_block. */
public class RetainedBlockExample extends Block implements ChaosRetainedBlock, ChaosBreakParticleProvider, SimpleWaterloggedBlock {
//#if MC >= 26.3
    //$$ public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
//#else
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
//#endif

    private static final ResourceLocation MODEL = ChaosLib.id("geo/example_animated_entity.geo.json");
    private static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_animated_entity.png");
    private static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_animated_entity.animation.json");
    private static final String CLIP = "animation.example_animated_entity.idle";
    private static final float BOUNDING_RADIUS = 1.5f;

    private static final ChaosRetainedAppearance APPEARANCE = ChaosRetainedAppearance.animated(MODEL, TEXTURE, ANIMATION, CLIP, BOUNDING_RADIUS);
    private static final String[] INTERACTION_PARTS = {"base", "torso", "head", "orb"};
    private static final ChaosShaderEffect.Applied ORB_GLOW = ChaosShaderEffects.glowMask(ChaosLib.id("example_retained_block_glow"), ChaosLib.id("textures/entity/example_animated_entity_glow.png")).with(1.0f);

    public RetainedBlockExample(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ChaosWaterlogging.WATERLOGGED, false));
    }

    @Override
    public @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos) {
        return ChaosBlockParticles.breakTexture(TEXTURE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ChaosWaterlogging.WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placedState = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return ChaosWaterlogging.placementState(placedState, context);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return ChaosWaterlogging.fluidState(state);
    }

//#if MC >= 26.3
    //$$ @Override
    //$$ protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        //$$ ChaosWaterlogging.scheduleFlow(state, level, ticks, pos);
        //$$ return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
//#else
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        ChaosWaterlogging.scheduleFlow(state, level, pos);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
//#endif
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
    public ChaosRetainedAppearance getAppearance(BlockState state) {
        return APPEARANCE;
    }

    @Override
    public ChaosShaderEffect.@Nullable Applied getShaderEffect(BlockState state) {
        return ORB_GLOW;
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

    @Override
    public String[] getInteractionParts(BlockState state) {
        return INTERACTION_PARTS;
    }
    @Override
    public boolean usesInteractionFaces(BlockState state, String part) {
        return "head".equals(part);
    }

    @Override
    public boolean usesAnimatedInteractionPose(BlockState state, String part) {
        return true;
    }
    @Override
    public boolean hasAnimatedCollision(BlockState state) {
        return true;
    }


    @Override
//#if MC >= 1.21.1
    //$$ protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
//#else
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
//#endif
        return ChaosRetainedBlockInteraction.buildShape(this, state);
    }

    @Override
//#if MC >= 1.21.1
    //$$ protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
//#else
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
//#endif
        if (!level.isClientSide()) {
            String part = ChaosRetainedBlockInteraction.resolvePart(level, this, state, hit).orElse("(none)");
            Direction localFace = ChaosRetainedBlockInteraction.resolveLocalFace(level, this, state, hit);
            ChaosLib.LOGGER.info("RetainedBlockExample clicked part: {}, local face: {}", part, localFace);
//#if MC >= 26.3
            //$$ player.sendOverlayMessage(Component.literal("Clicked part: " + part + ", face: " + localFace));
//#else
            player.displayClientMessage(Component.literal("Clicked part: " + part + ", face: " + localFace), true);
//#endif
        }
//#if MC >= 1.21.1
        //$$ return InteractionResult.SUCCESS;
//#else
        return InteractionResult.sidedSuccess(level.isClientSide());
//#endif
    }
}

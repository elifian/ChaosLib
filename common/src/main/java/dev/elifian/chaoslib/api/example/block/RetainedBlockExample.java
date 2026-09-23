package dev.elifian.chaoslib.api.example.block;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.particle.ChaosBlockParticles;
import dev.elifian.chaoslib.api.particle.ChaosBreakParticleProvider;
import dev.elifian.chaoslib.engine.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

/** Reference animated retained block, placeable as {@code chaoslib:example_retained_block}. */
public class RetainedBlockExample extends Block implements ChaosRetainedBlock, ChaosBreakParticleProvider {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final ResourceLocation MODEL = ChaosLib.id("geo/example_animated_entity.geo.json");
    private static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_animated_entity.png");
    private static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_animated_entity.animation.json");
    private static final String CLIP = "animation.example_animated_entity.idle";
    private static final float BOUNDING_RADIUS = 1.5f;

    private static final ChaosRetainedAppearance APPEARANCE =
            ChaosRetainedAppearance.animated(MODEL, TEXTURE, ANIMATION, CLIP, BOUNDING_RADIUS);

    public RetainedBlockExample(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos) {
        return ChaosBlockParticles.breakTexture(TEXTURE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
//#if MC >= 1.21.1
    protected RenderShape getRenderShape(BlockState state) {
//#else
        //$$ public RenderShape getRenderShape(BlockState state) {
//#endif
        return RenderShape.INVISIBLE;
    }

    @Override
    public ChaosRetainedAppearance getAppearance(BlockState state) {
        return APPEARANCE;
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
}

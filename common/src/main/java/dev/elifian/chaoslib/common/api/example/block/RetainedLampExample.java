package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.particle.ChaosBlockParticles;
import dev.elifian.chaoslib.common.api.particle.ChaosBreakParticleProvider;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.block.ChaosWaterlogging;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.3
//$$ import net.minecraft.util.RandomSource;
//#endif
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.LevelReader;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.world.level.ScheduledTickAccess;
//#endif
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * Always-lit retained cube: chaoslib:example_retained_lamp gives blue light, chaoslib:example_retained_white_lamp
 * white light that takes the colour of stained glass it passes. {@link ChaosShaderEffects#GLOW} keeps the texture
 * at full brightness; the vanilla light level makes it a real light source.
 */
public class RetainedLampExample extends Block
        implements ChaosRetainedBlock, ChaosBreakParticleProvider, SimpleWaterloggedBlock {
    /** Blue light derived from the lamp texture's average colour, brightness-normalised to full strength. */
    public static final int BLUE_LIGHT = 0x4688FF;
    /** Neutral light; stained glass on its path filters it into the glass colour. */
    public static final int WHITE_LIGHT = 0xFFFFFF;

    public static final ResourceLocation BLUE_TEXTURE = ChaosLib.id("textures/block/example_retained_lamp.png");
    public static final ResourceLocation WHITE_TEXTURE = ChaosLib.id("textures/block/example_retained_white_lamp.png");

    private static final ResourceLocation MODEL = ChaosLib.id("geo/example_retained_lamp.geo.json");
    private static final float BOUNDING_RADIUS = 0.9f;
    private static final ChaosShaderEffect.Applied GLOW = ChaosShaderEffects.GLOW.with(1.0f);

    private final int lightColor;
    private final ResourceLocation texture;
    private final ChaosRetainedAppearance appearance;

    public RetainedLampExample(Properties properties, int lightColor, ResourceLocation texture) {
        super(properties);
        this.lightColor = lightColor;
        this.texture = texture;
        this.appearance = ChaosRetainedAppearance.solidCube(MODEL, texture, BOUNDING_RADIUS);
        this.registerDefaultState(this.stateDefinition.any().setValue(ChaosWaterlogging.WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ChaosWaterlogging.WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return ChaosWaterlogging.placementState(this.defaultBlockState(), context);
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
    public @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos) {
        return ChaosBlockParticles.breakTexture(this.texture);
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
        return this.appearance;
    }

    @Override
    public int getLightColor(BlockState state) {
        return this.lightColor;
    }

    @Override
    public ChaosShaderEffect.@Nullable Applied getShaderEffect(BlockState state) {
        return GLOW;
    }
}

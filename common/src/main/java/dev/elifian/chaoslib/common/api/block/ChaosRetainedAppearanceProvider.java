package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * How the retained engine draws a block: instances are scanned from loaded sections and each appearance is one
 * indirect draw. There is no per-instance render hook; everything here derives from the block state and position, so
 * instances batch without Java work per frame. Changing appearance, such as a chest lid, goes through
 * {@link #predictAnimation} and {@link #predictAnimationWhile}. Your own block implements {@link ChaosRetainedBlock};
 * a block whose class you do not own gets a provider through {@link ChaosRetainedBlocks#register}.
 */
@ChaosApi.Since("3.1.0")
public interface ChaosRetainedAppearanceProvider {
    BlockPos[] NO_PARTNERS = new BlockPos[0];

    /** {@link #getLightColor} value for uncoloured light. */
    int NO_LIGHT_COLOR = -1;

    /** Appearance of the state, null to draw nothing (for example a waterlogged part). */
    @Nullable
    ChaosRetainedAppearance getAppearance(BlockState state);

    /**
     * Whether the appearance replaces the state's vanilla chunk model, read only for a block registered through
     * {@link ChaosRetainedBlocks#register}; false draws the appearance in addition to it. The model is left out only
     * while the retained engine runs, so switching the engine off or a failed start brings it back; see
     * {@link ChaosBlockModels} for what else a left-out model changes. Your own block hides its model through its render
     * shape instead, as the example {@link ChaosRetainedBlock}s return {@code RenderShape.INVISIBLE}.
     */
    @ChaosApi.Since("3.1.0")
    default boolean replacesModel(BlockState state) {
        return true;
    }

    /** Rotation about the Y axis, in 90-degree steps (0-3), applied to the model before placement. */
    default int getYawSteps(BlockState state) {
        return 0;
    }

    /** Animation cycle, 0-1, a newly scanned instance starts at. */
    default float getAnimationCycle(BlockState state) {
        return 0.0f;
    }

    /** X offset in blocks from the block's minimum corner to the model's placement point; default centred. */
    default float getOffsetX(BlockState state) {
        return 0.5f;
    }

    /** Y offset in blocks from the block's minimum corner to the model's placement point; default the floor. */
    default float getOffsetY(BlockState state) {
        return 0.0f;
    }

    /** Z offset in blocks from the block's minimum corner to the model's placement point; default centred. */
    default float getOffsetZ(BlockState state) {
        return 0.5f;
    }

    /** Uniform model scale; the appearance's bounding radius must already enclose the scaled model. */
    default float getScale(BlockState state) {
        return 1.0f;
    }

    /** RGBA8 multiplied into the appearance's own tint, or {@link ChaosRetainedAppearance#NO_TINT}. */
    default int getTint(BlockState state) {
        return ChaosRetainedAppearance.NO_TINT;
    }

    /**
     * 0xRRGGBB colour of the block light the state emits, or {@link #NO_LIGHT_COLOR}. Needs a vanilla light level
     * above 0; the colour changes how lit surfaces are tinted, never how far the light reaches.
     */
    default int getLightColor(BlockState state) {
        return NO_LIGHT_COLOR;
    }

    /** GLSL effect of the state's instances, null for none. */
    default ChaosShaderEffect.@Nullable Applied getShaderEffect(BlockState state) {
        return null;
    }

    /** Offsets of the blocks that replay a triggered animation together with this one. */
    default BlockPos[] getMultiblockPartnerOffsets(BlockState state) {
        return NO_PARTNERS;
    }

    /** Queried when the block is scanned in a world; the other positional variants work the same way. */
    default int getYawSteps(BlockGetter level, BlockPos pos, BlockState state) {
        return getYawSteps(state);
    }

    /** Yaw in degrees, yaw steps times 90 by default. Other angles disable face culling against neighbours. */
    default float getYawDegrees(BlockGetter level, BlockPos pos, BlockState state) {
        return (getYawSteps(level, pos, state) & 3) * 90.0f;
    }

    default float getAnimationCycle(BlockGetter level, BlockPos pos, BlockState state) {
        return getAnimationCycle(state);
    }

    default float getOffsetX(BlockGetter level, BlockPos pos, BlockState state) {
        return getOffsetX(state);
    }

    default float getOffsetY(BlockGetter level, BlockPos pos, BlockState state) {
        return getOffsetY(state);
    }

    default float getOffsetZ(BlockGetter level, BlockPos pos, BlockState state) {
        return getOffsetZ(state);
    }

    default float getScale(BlockGetter level, BlockPos pos, BlockState state) {
        return getScale(state);
    }

    default int getTint(BlockGetter level, BlockPos pos, BlockState state) {
        return getTint(state);
    }

    default ChaosShaderEffect.@Nullable Applied getShaderEffect(BlockGetter level, BlockPos pos, BlockState state) {
        return getShaderEffect(state);
    }

    /** Plays the cycle, 0-1, once on the client-side instance ahead of the server. */
    default void predictAnimation(Level level, BlockPos pos, float cycle) {
        if (level.isClientSide()) ChaosEngine.triggerBlockAnimation(pos.getX(), pos.getY(), pos.getZ(), cycle);
    }

    /** Client-side two-state cycle such as open and idle, switched whenever isActive changes; polled each tick. */
    default void predictAnimationWhile(Level level, BlockPos pos, float activeCycle, float idleCycle, BooleanSupplier isActive) {
        if (level.isClientSide()) {
            ChaosEngine.predictAnimation(pos.getX(), pos.getY(), pos.getZ(), activeCycle, idleCycle, isActive);
        }
    }
}

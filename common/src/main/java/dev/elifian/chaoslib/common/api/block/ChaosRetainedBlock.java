package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * Block drawn by the retained engine without a block entity: instances are scanned from loaded sections and each
 * appearance is one indirect draw. There is no per-instance render hook; everything here derives from the block
 * state and position, so instances batch without Java work per frame. Changing appearance, such as a chest lid,
 * goes through {@link #predictAnimation} and {@link #predictAnimationWhile}.
 */
@ChaosApi.Since("2.2.0")
public interface ChaosRetainedBlock {
    BlockPos[] NO_PARTNERS = new BlockPos[0];

    String[] NO_PARTS = new String[0];

    /** {@link #getLightColor} value for uncoloured light. */
    int NO_LIGHT_COLOR = -1;

    /** Appearance of the state, null to draw nothing (for example a waterlogged part). */
    @Nullable
    ChaosRetainedAppearance getAppearance(BlockState state);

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

    /** Bones that act as separate clickable zones, resolved through {@link ChaosRetainedBlockInteraction}. */
    default String[] getInteractionParts(BlockState state) {
        return NO_PARTS;
    }

    /**
     * Whether the part reacts to the face from {@link ChaosRetainedBlockInteraction#resolveLocalFace}. Only shown
     * by the interaction debug overlay; it does not restrict which faces resolve to the part.
     */
    default boolean usesInteractionFaces(BlockState state, String part) {
        return false;
    }
    /** Whether targeting and outlines of the part follow its animated bone pose. */
    default boolean usesAnimatedInteractionPose(BlockState state, String part) {
        return false;
    }
    /** Replaces the vanilla collision shape with server-authoritative oriented boxes of the animated parts. */
    default boolean hasAnimatedCollision(BlockState state) {
        return false;
    }

    /**
     * State the block item is drawn with in hand, inventory and item frames. Defaults to the default state facing
     * south and attached to the floor, for the properties it has.
     */
    default BlockState getItemDisplayState(ItemStack stack) {
        BlockState state = ((Block) this).defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        if (state.hasProperty(BlockStateProperties.ATTACH_FACE)) state = state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
        return state;
    }

    /** Queried when the block is scanned in a world; the other positional variants work the same way. */
    default int getYawSteps(BlockGetter level, BlockPos pos, BlockState state) {
        return getYawSteps(state);
    }

    /**
     * Whether an entity standing on an animated collision part moves with it. Called on the server for other
     * entities and on the client for the local player.
     */
    default boolean carriesEntity(BlockState state, String part, Entity entity) {
        return true;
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

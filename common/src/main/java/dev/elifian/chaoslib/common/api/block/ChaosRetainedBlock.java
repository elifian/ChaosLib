package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * A block category rendered by the retained population engine instead of a {@link
 * net.minecraft.world.level.block.entity.BlockEntity} and a per-object renderer: one engine instance per
 * block, scanned from loaded sections, drawn with the rest of its appearance's instances in one indirect
 * draw. There is intentionally no per-instance render hook; every method here is queried from {@code
 * BlockState} alone (plus, for the offset/tint/scale/effect hooks, world-independent per-instance data the
 * engine already tracks), so instances of the same state can be batched without visiting Java per instance.
 *
 * <p>Mutable per-instance appearance (e.g. a chest's open/closed cycle) goes through {@link
 * #predictAnimation} / {@link #predictAnimationWhile}, not through these hooks.
 */
public interface ChaosRetainedBlock {
    /** The empty partner-offset array returned by the default {@link #getMultiblockPartnerOffsets}. */
    BlockPos[] NO_PARTNERS = new BlockPos[0];

    /** The empty part-name array returned by the default {@link #getInteractionParts}. */
    String[] NO_PARTS = new String[0];

    /** Sentinel returned by {@link #getLightColor} for a state whose light is uncoloured. */
    int NO_LIGHT_COLOR = -1;

    /** The appearance this state renders with, or {@code null} to render nothing (e.g. a waterlogged part). */
    @Nullable
    ChaosRetainedAppearance getAppearance(BlockState state);

    /** Rotation about the Y axis, in 90-degree steps (0-3), applied to the model before placement. */
    default int getYawSteps(BlockState state) {
        return 0;
    }

    /** The animation cycle (0-1) a freshly scanned instance of this state starts at. */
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

    /** Uniform scale applied to the model. The appearance's {@code boundingRadius} must already enclose it. */
    default float getScale(BlockState state) {
        return 1.0f;
    }

    /** RGBA8 multiplied into the appearance's own tint, or {@link ChaosRetainedAppearance#NO_TINT}. */
    default int getTint(BlockState state) {
        return ChaosRetainedAppearance.NO_TINT;
    }

    /**
     * Packed {@code 0xRRGGBB} colour this state's emitted block light is tinted with when it reaches a
     * neighbouring vanilla-rendered surface, or {@link #NO_LIGHT_COLOR} for ordinary uncoloured light.
     * Only meaningful alongside a positive vanilla light emission ({@code Properties.lightLevel(...)});
     * the colour never changes how far the light itself travels, only how lit surfaces are recoloured.
     */
    default int getLightColor(BlockState state) {
        return NO_LIGHT_COLOR;
    }

    /** A GLSL effect applied to this state's instances, or {@code null} for none. */
    default ChaosShaderEffect.@Nullable Applied getShaderEffect(BlockState state) {
        return null;
    }

    /** Block-space offsets of other blocks that must replay this instance's triggered animation together. */
    default BlockPos[] getMultiblockPartnerOffsets(BlockState state) {
        return NO_PARTNERS;
    }

    /**
     * Names of the model's bones that act as separate clickable zones, resolved through {@link
     * ChaosRetainedBlockInteraction}; default none, meaning the block has no bone-level hit resolution and
     * {@code getShape}/{@code use} should fall back to the state's own logic.
     */
    default String[] getInteractionParts(BlockState state) {
        return NO_PARTS;
    }

    /**
     * Whether interaction code for the named part distinguishes the model-local face reported by
     * {@link ChaosRetainedBlockInteraction#resolveLocalFace}. Face-aware parts are shown by the interaction
     * debug overlay; this does not restrict which faces can resolve to the part.
     */
    default boolean usesInteractionFaces(BlockState state, String part) {
        return false;
    }
    /**
     * Whether the named interaction part follows its animated bone pose for targeting and outlines.
     */
    default boolean usesAnimatedInteractionPose(BlockState state, String part) {
        return false;
    }
    /**
     * Whether animated interaction parts replace this state's vanilla collision shape with server-authoritative
     * oriented collision boxes.
     */
    default boolean hasAnimatedCollision(BlockState state) {
        return false;
    }

    /** Positional variant of {@link #getYawSteps(BlockState)}; queried when the block is scanned in a world. */
    default int getYawSteps(BlockGetter level, BlockPos pos, BlockState state) {
        return getYawSteps(state);
    }

    /**
     * Whether an entity standing on an animated collision part is moved along with it. Called on the server
     * for non-player entities and on the client for the local player; default {@code true}.
     */
    default boolean carriesEntity(BlockState state, String part, Entity entity) {
        return true;
    }

    /**
     * Free rotation about the Y axis in degrees, applied to the model before placement; default {@code
     * getYawSteps * 90}. Non-multiples of 90 disable neighbour face occlusion for the instance.
     */
    default float getYawDegrees(BlockGetter level, BlockPos pos, BlockState state) {
        return (getYawSteps(level, pos, state) & 3) * 90.0f;
    }

    /** Positional variant of {@link #getAnimationCycle(BlockState)}. */
    default float getAnimationCycle(BlockGetter level, BlockPos pos, BlockState state) {
        return getAnimationCycle(state);
    }

    /** Positional variant of {@link #getOffsetX(BlockState)}. */
    default float getOffsetX(BlockGetter level, BlockPos pos, BlockState state) {
        return getOffsetX(state);
    }

    /** Positional variant of {@link #getOffsetY(BlockState)}. */
    default float getOffsetY(BlockGetter level, BlockPos pos, BlockState state) {
        return getOffsetY(state);
    }

    /** Positional variant of {@link #getOffsetZ(BlockState)}. */
    default float getOffsetZ(BlockGetter level, BlockPos pos, BlockState state) {
        return getOffsetZ(state);
    }

    /** Positional variant of {@link #getScale(BlockState)}. */
    default float getScale(BlockGetter level, BlockPos pos, BlockState state) {
        return getScale(state);
    }

    /** Positional variant of {@link #getTint(BlockState)}. */
    default int getTint(BlockGetter level, BlockPos pos, BlockState state) {
        return getTint(state);
    }

    /** Positional variant of {@link #getShaderEffect(BlockState)}. */
    default ChaosShaderEffect.@Nullable Applied getShaderEffect(BlockGetter level, BlockPos pos, BlockState state) {
        return getShaderEffect(state);
    }

    /** Plays the given cycle (0-1) once on the client-predicted instance at {@code pos}, ahead of the server. */
    default void predictAnimation(Level level, BlockPos pos, float cycle) {
        if (level.isClientSide()) {
            ChaosEngine.triggerBlockAnimation(pos.getX(), pos.getY(), pos.getZ(), cycle);
        }
    }

    /**
     * Client-predicts a two-state cycle (e.g. open/idle) at {@code pos}, retriggering whenever {@code
     * isActive} changes; polled once per tick.
     */
    default void predictAnimationWhile(Level level, BlockPos pos, float activeCycle, float idleCycle, BooleanSupplier isActive) {
        if (level.isClientSide()) {
            ChaosEngine.predictAnimation(pos.getX(), pos.getY(), pos.getZ(), activeCycle, idleCycle, isActive);
        }
    }
}

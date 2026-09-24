package dev.elifian.chaoslib.api.block;

import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.engine.ChaosEngine;
import net.minecraft.core.BlockPos;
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

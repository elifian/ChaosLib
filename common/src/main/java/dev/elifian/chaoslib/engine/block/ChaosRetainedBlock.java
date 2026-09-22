package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.engine.ChaosEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * A block category that renders an animated geo model without a {@code BlockEntity}.
 *
 * <p>Vanilla stores animated block visuals in block entities: a heap object, a chunk map entry, a ticker and
 * a per-object renderer call every frame. A retained block stores nothing per block. Its appearance is a pure
 * function of {@link BlockState}, and the client keeps only a compact per-section index of positions that
 * feeds the retained GPU instance table.
 *
 * <p>Implement this on the {@code Block} class itself. Blocks that also need mutable server-side data can
 * still use a block entity, but they must not rely on it for rendering.
 */
public interface ChaosRetainedBlock {
    /** Returns the render description for a state, or {@code null} when that state is invisible. */
    @Nullable
    ChaosRetainedAppearance getAppearance(BlockState state);

    /** Returns the number of 90-degree yaw steps applied to the model, derived from the state. */
    default int getYawSteps(BlockState state) {
        return 0;
    }

    /**
     * Returns the resting animation cycle in {@code [0, 1]} for a triggered {@link ChaosRetainedAppearance}
     * ({@link ChaosRetainedAppearance#triggered()}), e.g. {@code 1.0} for an open chest and {@code 0.0} for
     * a closed one. Read once on admission (section load, placement); ignored for looping/fixed-pose
     * appearances. The block itself drives further movement by calling
     * {@code ChaosEngine.retrigger(x, y, z, targetOpen)} on state changes.
     */
    default float getAnimationCycle(BlockState state) {
        return 0.0f;
    }

    /** Returns a vertical offset in blocks applied on top of the block position. */
    default float getOffsetY(BlockState state) {
        return 0.0f;
    }

    /**
     * Relative offsets (in blocks, from this block's own position) of other positions that must replay this
     * block's retained-animation trigger with the exact same target and timestamp - e.g. a double chest's
     * other half. Derived purely from {@link BlockState}, so resolving it never needs a level lookup.
     *
     * <p>Without this, each half of a multiblock structure would only animate from its own, separately
     * arriving block-update event; even a few ticks of packet/processing jitter between two otherwise
     * simultaneous updates is enough to make parts of one structure visibly drift apart instead of moving as
     * one. Returning a partner offset here makes the world index replay the identical trigger at that offset
     * too, instead of waiting for (and possibly never matching) that position's own update.
     *
     * <p>Empty by default: most retained blocks are not part of a multiblock structure.
     */
    default BlockPos[] getMultiblockPartnerOffsets(BlockState state) {
        return NO_PARTNERS;
    }

    /**
     * Retriggers this block's (and its {@link #getMultiblockPartnerOffsets partners'}) animation on the
     * client immediately, without waiting for a server round trip. For animations with no other
     * client-visible state to stay in lockstep with (e.g. a lever/button toggle) - for one that must line
     * up with some other client-observable condition (a menu screen opening, ...), use
     * {@link #predictAnimationWhile} instead. A no-op on the server; safe to call from common code that
     * runs on both sides.
     */
    default void predictAnimation(Level level, BlockPos pos, float cycle) {
        if (level.isClientSide()) {
            ChaosEngine.triggerBlockAnimation(pos.getX(), pos.getY(), pos.getZ(), cycle);
        }
    }

    /**
     * Ties this block's animation to an arbitrary client-observable condition instead of a guessed moment:
     * every frame, {@code isActive} is polled, and the instant it flips, {@code activeCycle}/{@code idleCycle}
     * plays - so the animation can never visibly drift apart from whatever {@code isActive} itself checks
     * (typically {@link ChaosEngine#isLocalPlayerMenuOpen()} for a block that opens a menu). Call
     * unconditionally from common code that runs on both sides; a no-op on the server.
     */
    default void predictAnimationWhile(Level level, BlockPos pos, float activeCycle, float idleCycle, BooleanSupplier isActive) {
        if (level.isClientSide()) {
            ChaosEngine.predictAnimation(pos.getX(), pos.getY(), pos.getZ(), activeCycle, idleCycle, isActive);
        }
    }

    /** Shared empty singleton for {@link #getMultiblockPartnerOffsets}'s common no-partner case. */
    BlockPos[] NO_PARTNERS = new BlockPos[0];
}

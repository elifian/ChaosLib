package dev.elifian.chaoslib.engine.block;

import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A block category that renders an animated geo model without a {@code BlockEntity}.
 *
 * <p>Vanilla stores animated block visuals in block entities: a heap object, a chunk map entry, a ticker and
 * a per-object renderer call every frame. A volume block stores nothing per block. Its appearance is a pure
 * function of {@link BlockState}, and the client keeps only a compact per-section index of positions that
 * feeds the retained GPU instance table.
 *
 * <p>Implement this on the {@code Block} class itself. Blocks that also need mutable server-side data can
 * still use a block entity, but they must not rely on it for rendering.
 */
public interface ChaosRetainedBlock {
    /** Returns the render description for a state, or {@code null} when that state is invisible. */
    @Nullable
    ChaosRetainedAppearance getVolumeAppearance(BlockState state);

    /** Returns the number of 90-degree yaw steps applied to the model, derived from the state. */
    default int getVolumeYawSteps(BlockState state) {
        return 0;
    }

    /**
     * Returns the resting animation cycle in {@code [0, 1]} for a triggered {@link ChaosRetainedAppearance}
     * ({@link ChaosRetainedAppearance#triggered()}), e.g. {@code 1.0} for an open chest and {@code 0.0} for
     * a closed one. Read once on admission (section load, placement); ignored for looping/fixed-pose
     * appearances. The block itself drives further movement by calling
     * {@code ChaosEngine.retrigger(x, y, z, targetOpen)} on state changes.
     */
    default float getVolumeAnimationCycle(BlockState state) {
        return 0.0f;
    }

    /** Returns a vertical offset in blocks applied on top of the block position. */
    default float getVolumeOffsetY(BlockState state) {
        return 0.0f;
    }
}

package dev.elifian.chaoslib.common.engine.hook;

import java.util.Set;
import net.minecraft.world.level.block.state.BlockState;

public interface AnimatedCollisionPalette {
    /**
     * Answers {@code maybeHas(states::contains)} from a per-container cache that is recomputed only for a different {@code states} set or after the palette was replaced wholesale.
     * Reads and writes belong to the thread that owns the chunk.
     */
    boolean chaoslib$mayHaveAnimatedCollision(Set<BlockState> states);
}

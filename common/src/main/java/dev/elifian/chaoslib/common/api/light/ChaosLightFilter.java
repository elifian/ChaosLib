package dev.elifian.chaoslib.common.api.light;

import net.minecraft.world.level.block.state.BlockState;

/**
 * Tints coloured light travelling through a block, like stained glass. Each channel of the returned
 * colour caps the corresponding light channel; white lets everything through. Implement on a
 * {@code Block} or register through {@link ChaosLightRegistry#registerFilter}.
 */
@FunctionalInterface
public interface ChaosLightFilter {
    /** Value meaning "does not filter". */
    int NONE = -1;

    /** Returns the filter colour as {@code 0xRRGGBB}, or {@link #NONE}. */
    int getLightFilter(BlockState state);
}

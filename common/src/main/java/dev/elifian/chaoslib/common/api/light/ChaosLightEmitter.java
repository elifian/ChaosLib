package dev.elifian.chaoslib.common.api.light;

import net.minecraft.world.level.block.state.BlockState;

/**
 * Supplies the colour of light emitted by a block. Brightness always comes from the vanilla
 * {@link BlockState#getLightEmission()}; this only chooses its hue. Implement on a {@code Block}
 * or register through {@link ChaosLightRegistry#registerEmitter}.
 */
@FunctionalInterface
public interface ChaosLightEmitter {
    /** Value meaning "no coloured light". */
    int NONE = -1;

    /** Returns the emitted colour as {@code 0xRRGGBB}, or {@link #NONE}. */
    int getLightColor(BlockState state);
}

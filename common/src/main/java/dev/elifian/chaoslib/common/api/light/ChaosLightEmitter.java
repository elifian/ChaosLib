package dev.elifian.chaoslib.common.api.light;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Colour of the light a block emits; brightness stays {@link BlockState#getLightEmission()}. Implement on the block
 * or register through {@link ChaosLightRegistry#registerEmitter}.
 */
@FunctionalInterface
@ChaosApi.Since("2.2.0")
public interface ChaosLightEmitter {
    /** Value meaning "no coloured light". */
    int NONE = -1;

    /** 0xRRGGBB, or {@link #NONE}. */
    int getLightColor(BlockState state);
}

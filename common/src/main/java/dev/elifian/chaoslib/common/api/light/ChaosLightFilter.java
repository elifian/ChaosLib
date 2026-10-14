package dev.elifian.chaoslib.common.api.light;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tint of coloured light passing through a block, like stained glass: each channel caps the light channel, white
 * passes everything. Implement on the block or register through {@link ChaosLightRegistry#registerFilter}.
 */
@FunctionalInterface
@ChaosApi.Since("2.2.0")
public interface ChaosLightFilter {
    /** Value meaning "does not filter". */
    int NONE = -1;

    /** 0xRRGGBB, or {@link #NONE}. */
    int getLightFilter(BlockState state);
}

package dev.elifian.chaoslib.common.api.light;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry of coloured light emitters and filters for arbitrary blocks, including vanilla and
 * third-party blocks. A block may alternatively implement {@link ChaosLightEmitter} or
 * {@link ChaosLightFilter} directly; registry entries take precedence over the block's own
 * implementation. Coloured light is client-side only and works identically with and without Iris
 * or Oculus, since propagation happens on the CPU.
 */
public final class ChaosLightRegistry {
    private static final Map<Block, ChaosLightEmitter> EMITTERS = new ConcurrentHashMap<>();
    private static final Map<Block, ChaosLightFilter> FILTERS = new ConcurrentHashMap<>();
    private static volatile int generation;

    private ChaosLightRegistry() {
    }

    /** Makes every state of {@code block} emit {@code rgb} coloured light at its vanilla light level. */
    public static void registerEmitter(Block block, int rgb) {
        registerEmitter(block, state -> rgb);
    }

    /** Registers a state-dependent coloured light emitter for {@code block}. */
    public static void registerEmitter(Block block, ChaosLightEmitter emitter) {
        EMITTERS.put(block, emitter);
        generation++;
    }

    /** Makes {@code block} tint light passing through it by {@code rgb}; white passes everything. */
    public static void registerFilter(Block block, int rgb) {
        registerFilter(block, state -> rgb);
    }

    /** Registers a state-dependent coloured light filter for {@code block}. */
    public static void registerFilter(Block block, ChaosLightFilter filter) {
        FILTERS.put(block, filter);
        generation++;
    }

    /** Removes any registered emitter and filter for {@code block}. */
    public static void unregister(Block block) {
        EMITTERS.remove(block);
        FILTERS.remove(block);
        generation++;
    }

    /**
     * Returns the RGB colour emitted by {@code state}, or {@link ChaosLightEmitter#NONE} when it does
     * not emit coloured light.
     */
    public static int emittedColor(BlockState state) {
        Block block = state.getBlock();
        ChaosLightEmitter emitter = EMITTERS.get(block);
        if (emitter == null && block instanceof ChaosLightEmitter own) {
            emitter = own;
        }
        return emitter == null ? ChaosLightEmitter.NONE : emitter.getLightColor(state);
    }

    /**
     * Returns the RGB tint applied to light passing through {@code state}, or
     * {@link ChaosLightFilter#NONE} when it does not filter. Stained glass and panes filter by their
     * map colour unless overridden.
     */
    public static int filterColor(BlockGetter level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        ChaosLightFilter filter = FILTERS.get(block);
        if (filter == null && block instanceof ChaosLightFilter own) {
            filter = own;
        }
        if (filter != null) {
            return filter.getLightFilter(state);
        }
        return block instanceof BeaconBeamBlock ? state.getMapColor(level, pos).col : ChaosLightFilter.NONE;
    }

    /** Returns whether {@code state} can emit coloured light through the registry or its own block. */
    public static boolean isEmitterBlock(BlockState state) {
        Block block = state.getBlock();
        return EMITTERS.containsKey(block) || block instanceof ChaosLightEmitter;
    }

    /** Counter that changes whenever registrations change; used to invalidate cached light. */
    public static int generation() {
        return generation;
    }
}

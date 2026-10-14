package dev.elifian.chaoslib.common.api.light;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coloured light emitters and filters for any block, vanilla and third-party included. Entries here override a
 * block's own {@link ChaosLightEmitter} or {@link ChaosLightFilter}. Coloured light is client-side and propagates on
 * the GPU, or on the CPU when block vertices are tinted without Sodium, so it looks the same with and without shader
 * packs.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosLightRegistry {
    private static final Map<Block, ChaosLightEmitter> EMITTERS = new ConcurrentHashMap<>();
    private static final Map<Block, ChaosLightFilter> FILTERS = new ConcurrentHashMap<>();
    private static volatile int generation;

    private ChaosLightRegistry() {
    }

    /** Every state of the block emits this colour at its vanilla light level. */
    public static void registerEmitter(Block block, int rgb) {
        registerEmitter(block, state -> rgb);
    }

    public static void registerEmitter(Block block, ChaosLightEmitter emitter) {
        EMITTERS.put(block, emitter);
        generation++;
    }

    /** Light passing through the block is multiplied by this colour; white passes everything. */
    public static void registerFilter(Block block, int rgb) {
        registerFilter(block, state -> rgb);
    }

    public static void registerFilter(Block block, ChaosLightFilter filter) {
        FILTERS.put(block, filter);
        generation++;
    }

    public static void unregister(Block block) {
        EMITTERS.remove(block);
        FILTERS.remove(block);
        generation++;
    }

    /** RGB colour the state emits, or {@link ChaosLightEmitter#NONE}. */
    public static int emittedColor(BlockState state) {
        Block block = state.getBlock();
        ChaosLightEmitter emitter = EMITTERS.get(block);
        if (emitter == null && block instanceof ChaosLightEmitter own) {
            emitter = own;
        }
        return emitter == null ? ChaosLightEmitter.NONE : emitter.getLightColor(state);
    }

    /**
     * RGB tint of light passing through the state, or {@link ChaosLightFilter#NONE}. Stained glass and panes filter
     * by their map colour unless overridden.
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

    public static boolean isEmitterBlock(BlockState state) {
        Block block = state.getBlock();
        return EMITTERS.containsKey(block) || block instanceof ChaosLightEmitter;
    }

    /** Changes with every registration change; cached light compares it to detect stale data. */
    public static int generation() {
        return generation;
    }
}

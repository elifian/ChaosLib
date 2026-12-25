package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.binding.ChaosBlockBindings;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Vanilla chunk models the client leaves out for blocks whose class you do not own and that ChaosLib draws another
 * way: by a {@code GeoBlockRenderer} for their block entity type, after {@link #hide}, or by the retained engine through
 * {@link ChaosRetainedBlocks} while it runs. Such a state's render shape reads {@code INVISIBLE} on the client, so
 * vanilla, Sodium and Embeddium meshing skip it, exactly as for a block of your own returning that shape, and it
 * occludes nothing, so neighbour faces against it are drawn. The item, break particles, collision and light stay; hit
 * particles, the crack overlay and the model of the block falling or pushed by a piston go. Register during mod
 * initialisation.
 */
@ChaosApi.Since("3.1.0")
public final class ChaosBlockModels {
    private static final ChaosBlockBindings<Boolean> HIDDEN = new ChaosBlockBindings<>(block -> null);

    private ChaosBlockModels() {
    }

    public static void hide(Block block) {
        HIDDEN.put(block, Boolean.TRUE);
    }

    public static void hide(TagKey<Block> tag) {
        HIDDEN.put(tag, Boolean.TRUE);
    }

    /** Whether the client leaves out the state's vanilla chunk model now; any thread, client only. */
    public static boolean hidden(BlockState state) {
        if (HIDDEN.of(state) != null) return true;
        if (state.getBlock() instanceof ChaosRetainedAppearanceProvider) return false;
        ChaosRetainedAppearanceProvider retained = ChaosRetainedBlocks.of(state);
        return retained != null && retained.replacesModel(state) && ChaosEngine.isRunning();
    }
}

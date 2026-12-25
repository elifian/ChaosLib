package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.binding.ChaosBlockBindings;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Retained drawing for any block: the block itself when it implements {@link ChaosRetainedAppearanceProvider} (as
 * every {@link ChaosRetainedBlock} does), else a provider registered for the block, else one registered for its first
 * tag. A foreign block's vanilla model is left out while the retained engine runs unless
 * {@link ChaosRetainedAppearanceProvider#replacesModel} says otherwise. Register on both sides
 * during mod initialisation, before a world loads; hitboxes built with {@code retained()} read it on the server too.
 */
@ChaosApi.Since("3.1.0")
public final class ChaosRetainedBlocks {
    private static final ChaosBlockBindings<ChaosRetainedAppearanceProvider> PROVIDERS = new ChaosBlockBindings<>(block -> block instanceof ChaosRetainedAppearanceProvider provider ? provider : null);

    private ChaosRetainedBlocks() {
    }

    public static void register(Block block, ChaosRetainedAppearanceProvider provider) {
        PROVIDERS.put(block, provider);
    }

    public static void register(TagKey<Block> tag, ChaosRetainedAppearanceProvider provider) {
        PROVIDERS.put(tag, provider);
    }

    /** The provider drawing the state, null when the retained engine does not draw it. */
    public static @Nullable ChaosRetainedAppearanceProvider of(BlockState state) {
        return PROVIDERS.of(state);
    }
}

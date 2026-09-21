package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Holds the resource-pack-driven {@link ChaosRetainedAppearance} overrides loaded by
 * {@link ChaosRetainedAppearanceLoader}, keyed by the overridden block's registry id.
 *
 * <p>{@link #resolve} is the single lookup path every caller (world scanning, item rendering) should use
 * instead of calling {@link ChaosRetainedBlock#getVolumeAppearance} directly, so a resource pack override
 * applies uniformly everywhere a block's appearance is read.
 */
@ClientOnly
public final class ChaosRetainedAppearanceRegistry {
    private static volatile Map<ResourceLocation, ChaosRetainedAppearance> OVERRIDES = Map.of();

    private ChaosRetainedAppearanceRegistry() {
    }

    public static void reload(ResourceManager resourceManager) {
        OVERRIDES = ChaosRetainedAppearanceLoader.loadAll(resourceManager);
    }

    /**
     * Returns the override for {@code block} if a resource pack supplied one, otherwise falls back to
     * {@code volumeBlock.getVolumeAppearance(state)}.
     */
    @Nullable
    public static ChaosRetainedAppearance resolve(ChaosRetainedBlock volumeBlock, Block block, BlockState state) {
        ChaosRetainedAppearance override = OVERRIDES.get(BuiltInRegistries.BLOCK.getKey(block));
        return override != null ? override : volumeBlock.getVolumeAppearance(state);
    }
}

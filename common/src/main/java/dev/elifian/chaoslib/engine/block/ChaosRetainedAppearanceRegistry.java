package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

@ClientOnly
public final class ChaosRetainedAppearanceRegistry {
    private static volatile Map<ResourceLocation, ChaosRetainedAppearance> OVERRIDES = Map.of();

    private ChaosRetainedAppearanceRegistry() {
    }

    public static void reload(ResourceManager resourceManager) {
        OVERRIDES = ChaosRetainedAppearanceLoader.loadAll(resourceManager);
    }

    @Nullable
    public static ChaosRetainedAppearance resolve(ChaosRetainedBlock retainedBlock, Block block, BlockState state) {
        ChaosRetainedAppearance override = OVERRIDES.get(BuiltInRegistries.BLOCK.getKey(block));
        return override != null ? override : retainedBlock.getAppearance(state);
    }
}

package dev.elifian.chaoslib.model.baked;

import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
@FunctionalInterface
public interface StaticGeoRenderModeSelector {
    StaticGeoRenderMode select(@Nullable BlockState state);
}

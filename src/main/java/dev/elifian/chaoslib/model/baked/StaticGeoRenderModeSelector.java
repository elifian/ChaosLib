package dev.elifian.chaoslib.model.baked;

import net.minecraft.block.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
@FunctionalInterface
public interface StaticGeoRenderModeSelector {
    StaticGeoRenderMode select(@Nullable BlockState state);
}

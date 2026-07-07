package dev.elifian.chaoslib.model.baked;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public enum StaticGeoRenderMode {
    NONE,
    ALL_BONES,
    STATIC_ONLY
}

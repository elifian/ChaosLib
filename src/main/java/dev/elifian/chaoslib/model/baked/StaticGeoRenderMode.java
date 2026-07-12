package dev.elifian.chaoslib.model.baked;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public enum StaticGeoRenderMode {
    NONE,
    ALL_BONES,
    STATIC_ONLY
}

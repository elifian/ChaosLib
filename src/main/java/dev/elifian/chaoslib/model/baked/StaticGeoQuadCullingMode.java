package dev.elifian.chaoslib.model.baked;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public enum StaticGeoQuadCullingMode {
    AUTO,
    FORCE_CULL,
    FORCE_NO_CULL
}

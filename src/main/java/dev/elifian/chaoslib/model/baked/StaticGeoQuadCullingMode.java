package dev.elifian.chaoslib.model.baked;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public enum StaticGeoQuadCullingMode {
    AUTO,
    FORCE_CULL,
    FORCE_NO_CULL
}

package dev.elifian.chaoslib.common.model;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public interface GeoResourceSet<T extends GeoAnimatable> {
    ResourceLocation getModelResource(T animatable);

    ResourceLocation getTextureResource(T animatable);

    @Nullable ResourceLocation getAnimationResource(T animatable);
}

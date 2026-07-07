package dev.elifian.chaoslib.model;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves model resources independently from rendering/runtime concerns.
 */
public interface GeoResourceSet<T extends GeoAnimatable> {
    Identifier getModelResource(T animatable);

    Identifier getTextureResource(T animatable);

    @Nullable Identifier getAnimationResource(T animatable);
}

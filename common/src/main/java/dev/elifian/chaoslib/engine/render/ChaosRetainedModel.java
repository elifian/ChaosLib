package dev.elifian.chaoslib.engine.render;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Immutable, shareable asset description used by a retained population renderer. */
public interface ChaosRetainedModel {
    ResourceLocation model();

    ResourceLocation texture();

    @Nullable
    ResourceLocation animation();

    float boundingRadius();
}

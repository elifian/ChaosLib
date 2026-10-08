package dev.elifian.chaoslib.common.engine.render;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public interface ChaosRetainedModel {
    ResourceLocation model();

    ResourceLocation texture();

    @Nullable
    ResourceLocation animation();

    float boundingRadius();
}

package dev.elifian.chaoslib.common.engine.entity;

import dev.elifian.chaoslib.common.engine.render.ChaosMaterial;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record ChaosRetainedEntityAppearance(
        ResourceLocation model,
        ResourceLocation texture,
        ChaosMaterial.Mode materialMode,
        @Nullable ResourceLocation animation,
        @Nullable String clip,
        float animationSpeed,
        float boundingRadius,
        int tint,
        boolean phaseByPosition,
        int transitionTicks
) {
    public static final int NO_TINT = 0xFFFFFFFF;

    public static ChaosRetainedEntityAppearance animated(
            ResourceLocation model,
            ResourceLocation texture,
            ResourceLocation animation,
            String clip,
            float boundingRadius
    ) {
        return new ChaosRetainedEntityAppearance(
                model, texture, ChaosMaterial.Mode.CUTOUT, animation, clip,
                1.0f, boundingRadius, NO_TINT, true, 0);
    }

    public static ChaosRetainedEntityAppearance fixedPose(
            ResourceLocation model,
            ResourceLocation texture,
            float boundingRadius
    ) {
        return new ChaosRetainedEntityAppearance(
                model, texture, ChaosMaterial.Mode.CUTOUT, null, null,
                0.0f, boundingRadius, NO_TINT, false, 0);
    }

    public ChaosRetainedEntityAppearance withTransitionTicks(int transitionTicks) {
        return new ChaosRetainedEntityAppearance(
                this.model, this.texture, this.materialMode, this.animation, this.clip,
                this.animationSpeed, this.boundingRadius, this.tint, this.phaseByPosition, transitionTicks);
    }
}

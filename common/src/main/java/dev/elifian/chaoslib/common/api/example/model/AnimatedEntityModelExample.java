package dev.elifian.chaoslib.common.api.example.model;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.example.entity.AnimatedEntityExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import net.minecraft.resources.ResourceLocation;

/** Shared immutable assets for {@link AnimatedEntityExample}. */
public final class AnimatedEntityModelExample implements ChaosRetainedModel {
    public static final AnimatedEntityModelExample INSTANCE = new AnimatedEntityModelExample();
    public static final ResourceLocation MODEL = ChaosLib.id("geo/example_animated_entity.geo.json");
    public static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_animated_entity.png");
    public static final ResourceLocation ANIMATION =
            ChaosLib.id("animations/example_animated_entity.animation.json");

    private AnimatedEntityModelExample() {
    }

    @Override public ResourceLocation model() { return MODEL; }
    @Override public ResourceLocation texture() { return TEXTURE; }
    @Override public ResourceLocation animation() { return ANIMATION; }
    @Override public float boundingRadius() { return 1.5f; }
}

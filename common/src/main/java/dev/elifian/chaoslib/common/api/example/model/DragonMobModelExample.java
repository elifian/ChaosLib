package dev.elifian.chaoslib.common.api.example.model;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import net.minecraft.resources.ResourceLocation;

/** Shared immutable assets for {@link DragonMobExample}; pose selection belongs to its renderer. */
public final class DragonMobModelExample implements ChaosRetainedModel {
    public static final DragonMobModelExample INSTANCE = new DragonMobModelExample();
    public static final ResourceLocation MODEL = ChaosLib.id("geo/example_dragon.geo.json");
    public static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_dragon.png");
    public static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_dragon.animation.json");

    private DragonMobModelExample() {
    }

    @Override public ResourceLocation model() { return MODEL; }
    @Override public ResourceLocation texture() { return TEXTURE; }
    @Override public ResourceLocation animation() { return ANIMATION; }
    @Override public float boundingRadius() { return 5.0f; }
}

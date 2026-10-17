package dev.elifian.chaoslib.common.api.example.model;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.example.entity.SpiderMobExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import net.minecraft.resources.ResourceLocation;

/** Shared immutable assets for {@link SpiderMobExample}. */
public final class SpiderMobModelExample implements ChaosRetainedModel {
    public static final SpiderMobModelExample INSTANCE = new SpiderMobModelExample();
    public static final ResourceLocation MODEL = ChaosLib.id("geo/example_spider.geo.json");
    public static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_spider.png");
    public static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_spider.animation.json");

    private SpiderMobModelExample() {
    }

    @Override public ResourceLocation model() { return MODEL; }
    @Override public ResourceLocation texture() { return TEXTURE; }
    @Override public ResourceLocation animation() { return ANIMATION; }
    @Override public float boundingRadius() { return 2.0f; }
}

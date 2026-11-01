package dev.elifian.chaoslib.common.api.example.model;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.example.entity.WallCrawlerExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import net.minecraft.resources.ResourceLocation;

/** Shared immutable assets for {@link WallCrawlerExample}; its own model and texture, the spider's animation. */
public final class CrawlerMobModelExample implements ChaosRetainedModel {
    public static final CrawlerMobModelExample INSTANCE = new CrawlerMobModelExample();
    public static final ResourceLocation MODEL = ChaosLib.id("geo/example_crawler.geo.json");
    public static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_crawler.png");
    public static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_spider.animation.json");

    private CrawlerMobModelExample() {
    }

    @Override public ResourceLocation model() { return MODEL; }
    @Override public ResourceLocation texture() { return TEXTURE; }
    @Override public ResourceLocation animation() { return ANIMATION; }
    @Override public float boundingRadius() { return 2.0f; }
}

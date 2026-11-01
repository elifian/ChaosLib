package dev.elifian.chaoslib.common.api.example.renderer;

import dev.elifian.chaoslib.common.api.example.entity.WallCrawlerExample;
import dev.elifian.chaoslib.common.api.example.model.CrawlerMobModelExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.common.engine.render.ChaosPosedRetainedEntityRenderer;

/** Draws the wall crawler with its own model, legs where the walker put them. */
public final class CrawlerMobRetainedRenderer extends ChaosPosedRetainedEntityRenderer<WallCrawlerExample> {
    @Override
    protected ChaosRetainedModel model() {
        return CrawlerMobModelExample.INSTANCE;
    }
}

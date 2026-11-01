package dev.elifian.chaoslib.common.api.example.renderer;

import dev.elifian.chaoslib.common.api.example.entity.GroundWalkerExample;
import dev.elifian.chaoslib.common.api.example.model.SpiderMobModelExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.common.engine.render.ChaosPosedRetainedEntityRenderer;

/** Draws the ground walker with the same model as the spider, legs where the walker put them. */
public final class GroundWalkerRetainedRenderer extends ChaosPosedRetainedEntityRenderer<GroundWalkerExample> {
    @Override
    protected ChaosRetainedModel model() {
        return SpiderMobModelExample.INSTANCE;
    }
}

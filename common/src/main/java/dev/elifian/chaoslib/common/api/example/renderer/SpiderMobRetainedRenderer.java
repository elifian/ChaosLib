package dev.elifian.chaoslib.common.api.example.renderer;

import dev.elifian.chaoslib.common.api.example.entity.SpiderMobExample;
import dev.elifian.chaoslib.common.api.example.model.SpiderMobModelExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.common.engine.render.ChaosPosedRetainedEntityRenderer;

/** Retained renderer that draws the pose the entity also uses for its hitboxes, with the legs where the walker put them. */
public final class SpiderMobRetainedRenderer extends ChaosPosedRetainedEntityRenderer<SpiderMobExample> {
    @Override
    protected ChaosRetainedModel model() {
        return SpiderMobModelExample.INSTANCE;
    }
}

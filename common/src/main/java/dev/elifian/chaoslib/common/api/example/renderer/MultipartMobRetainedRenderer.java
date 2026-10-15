package dev.elifian.chaoslib.common.api.example.renderer;

import dev.elifian.chaoslib.common.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.common.api.example.model.MultipartMobModelExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.common.engine.render.ChaosPosedRetainedEntityRenderer;

/** Retained renderer that draws the pose the entity also uses for its hitboxes. */
public final class MultipartMobRetainedRenderer extends ChaosPosedRetainedEntityRenderer<MultipartMobExample> {
    @Override
    protected ChaosRetainedModel model() {
        return MultipartMobModelExample.INSTANCE;
    }
}

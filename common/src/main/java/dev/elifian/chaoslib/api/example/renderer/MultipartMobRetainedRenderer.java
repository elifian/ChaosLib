package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.api.example.model.MultipartMobModelExample;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.engine.render.ChaosPosedRetainedEntityRenderer;

/**
 * Retained multipart renderer sharing the entity's single pose decision with authoritative hitboxes.
 */
public final class MultipartMobRetainedRenderer extends ChaosPosedRetainedEntityRenderer<MultipartMobExample> {
    @Override
    protected ChaosRetainedModel model() {
        return MultipartMobModelExample.INSTANCE;
    }
}

package dev.elifian.chaoslib.common.api.example.renderer;

import dev.elifian.chaoslib.common.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.common.api.example.model.MultipartMobModelExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.common.engine.render.ChaosPosedRetainedEntityRenderer;

/**
 * Retained multipart renderer sharing the entity's single pose decision with authoritative hitboxes.
 */
public final class MultipartMobRetainedRenderer extends ChaosPosedRetainedEntityRenderer<MultipartMobExample> {
    @Override
    protected ChaosRetainedModel model() {
        return MultipartMobModelExample.INSTANCE;
    }
}

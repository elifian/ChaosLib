package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.api.example.model.DragonMobModelExample;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.engine.render.ChaosPosedRetainedEntityRenderer;

/**
 * Retained dragon renderer; model assets, material and pose mapping are separate from entity logic.
 */
public final class DragonMobRetainedRenderer extends ChaosPosedRetainedEntityRenderer<DragonMobExample> {
    @Override
    protected ChaosRetainedModel model() {
        return DragonMobModelExample.INSTANCE;
    }
}

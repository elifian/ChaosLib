package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.api.example.model.DragonMobModelExample;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffects;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.engine.render.ChaosPosedRetainedEntityRenderer;
import org.jetbrains.annotations.Nullable;

/**
 * Retained dragon renderer; model assets, material and pose mapping are separate from entity logic.
 */
public final class DragonMobRetainedRenderer extends ChaosPosedRetainedEntityRenderer<DragonMobExample> {
    /** Full strength, one colour cycle every two seconds, two hue bands across the texture. */
    private static final ChaosShaderEffect.Applied RAINBOW = ChaosShaderEffects.RAINBOW.with(1.0f, 0.5f, 2.0f, 0.0f);

    @Override
    protected ChaosRetainedModel model() {
        return DragonMobModelExample.INSTANCE;
    }

    @Override
    public ChaosShaderEffect.@Nullable Applied shaderEffect(DragonMobExample entity) {
        return entity.isRainbow() ? RAINBOW : null;
    }
}

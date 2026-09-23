package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.animation.RawAnimation;
import dev.elifian.chaoslib.api.example.entity.AnimatedEntityExample;
import dev.elifian.chaoslib.api.example.model.AnimatedEntityModelExample;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffects;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.engine.render.ChaosRenderPose;
import dev.elifian.chaoslib.engine.render.ChaosStatefulRetainedEntityRenderer;
import dev.elifian.chaoslib.engine.render.SimpleChaosRenderPose;
import org.jetbrains.annotations.Nullable;

/**
 * Declarative retained renderer; entity logic supplies only its active flag. The spinning orb on top
 * glows through {@link ChaosShaderEffects#glowMask glow mask}, also under a shader pack.
 */
public final class AnimatedEntityRetainedRenderer
        extends ChaosStatefulRetainedEntityRenderer<AnimatedEntityExample, Boolean> {
    private static final ChaosRenderPose ACTIVE = pose("animation.example_animated_entity.active");
    private static final ChaosRenderPose IDLE = pose("animation.example_animated_entity.idle");
    /** The mask is opaque only over the orb's UV net, so the orb glows at full strength. */
    private static final ChaosShaderEffect.Applied ORB_GLOW = ChaosShaderEffects.glowMask(
            ChaosLib.id("example_animated_entity_glow"),
            ChaosLib.id("textures/entity/example_animated_entity_glow.png")).with(1.0f);

    @Override
    protected ChaosRetainedModel model() {
        return AnimatedEntityModelExample.INSTANCE;
    }

    @Override
    protected Boolean state(AnimatedEntityExample entity) {
        return entity.isActive();
    }

    @Override
    protected ChaosRenderPose pose(Boolean active) {
        return active ? ACTIVE : IDLE;
    }

    @Override
    public ChaosShaderEffect.@Nullable Applied shaderEffect(AnimatedEntityExample entity) {
        return ORB_GLOW;
    }

    @Override
    protected boolean phaseByPosition() {
        return true;
    }

    private static ChaosRenderPose pose(String clip) {
        return new SimpleChaosRenderPose(RawAnimation.begin().thenLoop(clip), clip);
    }
}

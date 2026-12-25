package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.ChaosAnimationProvider;
import dev.elifian.chaoslib.common.api.animation.PlayState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.api.example.model.AnimatedEntityModelExample;
import dev.elifian.chaoslib.common.api.model.GeoModel;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.animal.pig.Pig;
//#else
import net.minecraft.world.entity.animal.Pig;
//#endif

/** Animations for the vanilla pig, whose class ChaosLib does not own: idle while standing, active while walking. */
public final class VanillaPigAnimationExample implements ChaosAnimationProvider<Pig> {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.example_animated_entity.idle");
    private static final RawAnimation ACTIVE = RawAnimation.begin().thenLoop("animation.example_animated_entity.active");

    @Override
    public void registerControllers(ChaosAnimated<Pig> animated, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(animated, 4, VanillaPigAnimationExample::move));
    }

    private static PlayState move(AnimationState<ChaosAnimated<Pig>> state) {
        return state.setAndContinue(state.isMoving() ? ACTIVE : IDLE);
    }

    /** Geo model of a foreign entity: typed on {@code ChaosAnimated<Pig>}. */
    public static final class Model extends GeoModel<ChaosAnimated<Pig>> {
        @Override
        public ResourceLocation getModelResource(ChaosAnimated<Pig> animatable) {
            return AnimatedEntityModelExample.MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(ChaosAnimated<Pig> animatable) {
            return AnimatedEntityModelExample.TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(ChaosAnimated<Pig> animatable) {
            return AnimatedEntityModelExample.ANIMATION;
        }
    }
}

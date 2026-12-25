package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.ChaosAnimationProvider;
import dev.elifian.chaoslib.common.api.animation.PlayState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.api.model.GeoModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** Animations for the vanilla barrel, whose class ChaosLib does not own: a chest replaces its model and opens with the barrel. */
public final class VanillaBarrelAnimationExample implements ChaosAnimationProvider<BarrelBlockEntity> {
    private static final RawAnimation OPEN = RawAnimation.begin().thenPlayAndHold("animation.example_retained_chest.lid");

    @Override
    public void registerControllers(ChaosAnimated<BarrelBlockEntity> animated, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(animated, 2, VanillaBarrelAnimationExample::lid));
    }

    private static PlayState lid(AnimationState<ChaosAnimated<BarrelBlockEntity>> state) {
        return state.getAnimatable().owner().getBlockState().getValue(BarrelBlock.OPEN) ? state.setAndContinue(OPEN) : PlayState.STOP;
    }

    /** Geo model of a foreign block entity: typed on {@code ChaosAnimated<BarrelBlockEntity>}. */
    public static final class Model extends GeoModel<ChaosAnimated<BarrelBlockEntity>> {
        private static final ResourceLocation MODEL = ChaosLib.id("geo/example_retained_chest.geo.json");
        private static final ResourceLocation TEXTURE = ChaosLib.id("textures/block/example_retained_chest.png");
        private static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_retained_chest.animation.json");

        @Override
        public ResourceLocation getModelResource(ChaosAnimated<BarrelBlockEntity> animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(ChaosAnimated<BarrelBlockEntity> animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(ChaosAnimated<BarrelBlockEntity> animatable) {
            return ANIMATION;
        }
    }
}

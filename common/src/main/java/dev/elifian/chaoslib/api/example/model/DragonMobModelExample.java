package dev.elifian.chaoslib.api.example.model;

import dev.elifian.chaoslib.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.api.example.entity.DragonRig;

import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.model.AnimatedBoneSelection;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/** Client model for {@link DragonMobExample}. */
public final class DragonMobModelExample extends GeoModel<DragonMobExample> {
    public static final DragonMobModelExample INSTANCE = new DragonMobModelExample();

    private DragonMobModelExample() {
    }

    @Override
    public ResourceLocation getModelResource(DragonMobExample animatable) {
        return DragonRig.MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(DragonMobExample animatable) {
        return DragonRig.TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(DragonMobExample animatable) {
        return DragonRig.ANIMATION;
    }

    @Override
    public AnimatedBoneSelection getLiveRenderBones(DragonMobExample animatable) {
        return AnimatedBoneSelection.all();
    }

    @Override
    public Set<String> getTrackedBones(DragonMobExample animatable) {
        return animatable.getTrackedBones();
    }

    @Override
    public boolean usePoseCache(DragonMobExample animatable) {
        return false;
    }
}

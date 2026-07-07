package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.model.AnimatedBoneSelection;
import net.minecraft.util.Identifier;

/** Client model exporting tracked multipart bones every frame. */
public final class MultipartMobModelExample extends GeoModel<MultipartMobExample> {
    public static final MultipartMobModelExample INSTANCE = new MultipartMobModelExample();
    private static final Identifier MODEL = new Identifier("example_mod", "geo/multipart_mob.geo.json");
    private static final Identifier TEXTURE = new Identifier("example_mod", "textures/entity/multipart_mob.png");
    private static final Identifier ANIMATION = new Identifier("example_mod", "animations/multipart_mob.animation.json");

    private MultipartMobModelExample() {
    }

    @Override public Identifier getModelResource(MultipartMobExample animatable) { return MODEL; }
    @Override public Identifier getTextureResource(MultipartMobExample animatable) { return TEXTURE; }
    @Override public Identifier getAnimationResource(MultipartMobExample animatable) { return ANIMATION; }
    @Override public AnimatedBoneSelection getLiveRenderBones(MultipartMobExample animatable) { return AnimatedBoneSelection.all(); }
    @Override public java.util.Set<String> getTrackedBones(MultipartMobExample animatable) { return animatable.getTrackedBones(); }
    @Override public boolean usePoseCache(MultipartMobExample animatable) { return false; }
}

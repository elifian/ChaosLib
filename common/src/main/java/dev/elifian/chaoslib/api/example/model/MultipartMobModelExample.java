package dev.elifian.chaoslib.api.example.model;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import net.minecraft.resources.ResourceLocation;

/** Shared immutable assets for {@link dev.elifian.chaoslib.api.example.entity.MultipartMobExample}. */
public final class MultipartMobModelExample implements ChaosRetainedModel {
    public static final MultipartMobModelExample INSTANCE = new MultipartMobModelExample();
    public static final ResourceLocation MODEL = ChaosLib.id("geo/example_multipart_entity.geo.json");
    public static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_multipart_entity.png");
    public static final ResourceLocation ANIMATION =
            ChaosLib.id("animations/example_multipart_entity.animation.json");

    private MultipartMobModelExample() {
    }

    @Override public ResourceLocation model() { return MODEL; }
    @Override public ResourceLocation texture() { return TEXTURE; }
    @Override public ResourceLocation animation() { return ANIMATION; }
    @Override public float boundingRadius() { return 2.5f; }
}

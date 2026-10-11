package dev.elifian.chaoslib.common.api.example.model;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import net.minecraft.resources.ResourceLocation;

/** Shared immutable assets for {@link MultipartMobExample}. */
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

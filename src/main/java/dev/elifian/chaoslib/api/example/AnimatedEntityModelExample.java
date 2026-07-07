package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.model.GeoModel;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;

/** Client model for {@link AnimatedEntityExample}. */
public final class AnimatedEntityModelExample extends GeoModel<AnimatedEntityExample> {
    public static final AnimatedEntityModelExample INSTANCE = new AnimatedEntityModelExample();
    private static final Identifier MODEL = new Identifier("example_mod", "geo/animated_entity.geo.json");
    private static final Identifier TEXTURE = new Identifier("example_mod", "textures/entity/animated_entity.png");
    private static final Identifier ANIMATION = new Identifier("example_mod", "animations/animated_entity.animation.json");

    private AnimatedEntityModelExample() {
    }

    @Override public Identifier getModelResource(AnimatedEntityExample animatable) { return MODEL; }
    @Override public Identifier getTextureResource(AnimatedEntityExample animatable) { return TEXTURE; }
    @Override public Identifier getAnimationResource(AnimatedEntityExample animatable) { return ANIMATION; }

    @Override
    public RenderLayer getRenderType(AnimatedEntityExample animatable, Identifier texture) {
        return RenderLayer.getEntityTranslucent(texture);
    }
}

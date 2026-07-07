package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.renderer.GeoEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;

/** Register this renderer for the example entity type during client setup. */
public final class AnimatedEntityRendererExample extends GeoEntityRenderer<AnimatedEntityExample> {
    public AnimatedEntityRendererExample(EntityRendererFactory.Context context) {
        super(context, AnimatedEntityModelExample.INSTANCE);
        this.shadowRadius = 0.0f;
    }
}

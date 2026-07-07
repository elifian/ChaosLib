package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.renderer.GeoEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;

public final class MultipartMobRendererExample extends GeoEntityRenderer<MultipartMobExample> {
    public MultipartMobRendererExample(EntityRendererFactory.Context context) {
        super(context, MultipartMobModelExample.INSTANCE);
        this.shadowRadius = 0.5f;
    }
}

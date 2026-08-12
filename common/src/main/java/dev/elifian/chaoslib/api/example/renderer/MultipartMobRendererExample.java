package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.api.example.model.MultipartMobModelExample;

import dev.elifian.chaoslib.api.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Entity renderer for {@link MultipartMobExample}.
 */
public final class MultipartMobRendererExample extends GeoEntityRenderer<MultipartMobExample> {
    public MultipartMobRendererExample(EntityRendererProvider.Context context) {
        super(context, MultipartMobModelExample.INSTANCE);
        this.shadowRadius = 0.5f;
    }
}

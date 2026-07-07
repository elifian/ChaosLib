package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;

public final class ProceduralBlockRendererExample extends GeoBlockRenderer<ProceduralBlockEntityExample> {
    public ProceduralBlockRendererExample(BlockEntityRendererFactory.Context context) {
        super(ProceduralBlockModelExample.INSTANCE);
    }
}

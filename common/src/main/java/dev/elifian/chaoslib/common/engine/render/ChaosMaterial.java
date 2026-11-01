package dev.elifian.chaoslib.common.engine.render;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//#endif

public record ChaosMaterial(ResourceLocation texture, Mode mode) {
    public enum Mode {
        CUTOUT,
        TRANSLUCENT,
        EMISSIVE
    }

    public ChaosMaterial {
        if (texture == null || mode == null) throw new IllegalArgumentException("texture and mode are required");
    }

    public static ChaosMaterial cutout(ResourceLocation texture) {
        return new ChaosMaterial(texture, Mode.CUTOUT);
    }

    public RenderType renderType() {
        return switch (this.mode) {
//#if MC >= 26.3
            //$$ case CUTOUT -> RenderTypes.entityCutoutCull(this.texture);
//#else
            case CUTOUT -> RenderType.entityCutout(this.texture);
//#endif
//#if MC >= 26.3
            //$$ case TRANSLUCENT -> RenderTypes.entityTranslucent(this.texture);
//#else
            case TRANSLUCENT -> RenderType.entityTranslucent(this.texture);
//#endif
//#if MC >= 26.3
            //$$ case EMISSIVE -> RenderTypes.entityCutout(this.texture);
//#else
            case EMISSIVE -> RenderType.entityCutoutNoCull(this.texture);
//#endif
        };
    }
}

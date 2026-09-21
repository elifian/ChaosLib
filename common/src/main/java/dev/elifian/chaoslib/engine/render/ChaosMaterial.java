package dev.elifian.chaoslib.engine.render;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Shared material declaration; render types are resolved once when a draw population is registered. */
public record ChaosMaterial(ResourceLocation texture, Mode mode) {
    public enum Mode {
        CUTOUT,
        TRANSLUCENT,
        EMISSIVE
    }

    public ChaosMaterial {
        if (texture == null || mode == null) {
            throw new IllegalArgumentException("texture and mode are required");
        }
    }

    public static ChaosMaterial cutout(ResourceLocation texture) {
        return new ChaosMaterial(texture, Mode.CUTOUT);
    }

    public RenderType renderType() {
        return switch (this.mode) {
            case CUTOUT -> RenderType.entityCutout(this.texture);
            case TRANSLUCENT -> RenderType.entityTranslucent(this.texture);
            case EMISSIVE -> RenderType.entityCutoutNoCull(this.texture);
        };
    }
}

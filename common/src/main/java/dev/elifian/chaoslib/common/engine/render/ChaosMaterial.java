package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//#endif

public record ChaosMaterial(ResourceLocation texture, Mode mode) {
    public enum Mode {
        SOLID,
        CUTOUT,
        TRANSLUCENT,
        EMISSIVE,
        OUTLINE
    }

    public ChaosMaterial {
        if (texture == null || mode == null) throw new IllegalArgumentException("texture and mode are required");
    }

    public static ChaosMaterial cutout(ResourceLocation texture) {
        return new ChaosMaterial(texture, Mode.CUTOUT);
    }

    /**
     * The material a block entity visual's draw takes with {@code effect}. The render type picks the blend state, and under
     * a shader pack the pack program: a translucent effect draws in the blended runs after the others, an opaque one with
     * the pack's solid entity program, which has no alpha test.
     */
    public static ChaosMaterial of(ResourceLocation texture, @Nullable ChaosShaderEffect effect) {
        if (effect == null) return new ChaosMaterial(texture, Mode.CUTOUT);
        if (effect.translucent()) return new ChaosMaterial(texture, Mode.TRANSLUCENT);
        if (effect.outline()) return new ChaosMaterial(texture, Mode.OUTLINE);
        return new ChaosMaterial(texture, effect.opaque() ? Mode.SOLID : Mode.CUTOUT);
    }

    public RenderType renderType() {
        return switch (this.mode) {
//#if MC >= 26.3
            //$$ case SOLID -> RenderTypes.entitySolid(this.texture);
//#else
            case SOLID -> RenderType.entitySolid(this.texture);
//#endif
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
//#if MC >= 26.3
            //$$ case OUTLINE -> RenderTypes.outline(this.texture);
//#else
            case OUTLINE -> RenderType.outline(this.texture);
//#endif
        };
    }
}

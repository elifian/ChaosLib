package dev.elifian.chaoslib.api.model.render;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

@ClientOnly
public enum GeoBoneMaterial {
    SOLID {
        @Override
        public RenderType getLiveRenderLayer(ResourceLocation texture) {
            return RenderType.entitySolid(texture);
        }
    },
    CUTOUT {
        @Override
        public RenderType getLiveRenderLayer(ResourceLocation texture) {
            return RenderType.entityCutoutNoCull(texture);
        }
    },
    TRANSLUCENT {
        @Override
        public RenderType getLiveRenderLayer(ResourceLocation texture) {
            return RenderType.entityTranslucent(texture);
        }
    };

    public abstract RenderType getLiveRenderLayer(ResourceLocation texture);
}

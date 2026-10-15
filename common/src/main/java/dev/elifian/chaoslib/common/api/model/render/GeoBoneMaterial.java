package dev.elifian.chaoslib.common.api.model.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

@ClientOnly
@ChaosApi.Since("2.2.0")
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

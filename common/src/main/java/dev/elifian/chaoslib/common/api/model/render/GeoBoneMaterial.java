package dev.elifian.chaoslib.common.api.model.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//#endif

@ClientOnly
@ChaosApi.Since("2.2.0")
public enum GeoBoneMaterial {
    SOLID {
        @Override
        public RenderType getLiveRenderLayer(ResourceLocation texture) {
//#if MC >= 26.3
            //$$ return RenderTypes.entitySolid(texture);
//#else
            return RenderType.entitySolid(texture);
//#endif
        }
    },
    CUTOUT {
        @Override
        public RenderType getLiveRenderLayer(ResourceLocation texture) {
//#if MC >= 26.3
            //$$ return RenderTypes.entityCutout(texture);
//#else
            return RenderType.entityCutoutNoCull(texture);
//#endif
        }
    },
    TRANSLUCENT {
        @Override
        public RenderType getLiveRenderLayer(ResourceLocation texture) {
//#if MC >= 26.3
            //$$ return RenderTypes.entityTranslucent(texture);
//#else
            return RenderType.entityTranslucent(texture);
//#endif
        }
    };

    public abstract RenderType getLiveRenderLayer(ResourceLocation texture);
}

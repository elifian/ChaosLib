package dev.elifian.chaoslib.api.model.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
public enum GeoBoneMaterial {
    SOLID {
        @Override
        public RenderLayer getLiveRenderLayer(Identifier texture) {
            return RenderLayer.getEntitySolid(texture);
        }

        @Override
        public @Nullable RenderLayer getStaticRenderLayer(Identifier texture) {
            return RenderLayer.getSolid();
        }
    },
    CUTOUT {
        @Override
        public RenderLayer getLiveRenderLayer(Identifier texture) {
            return RenderLayer.getEntityCutoutNoCull(texture);
        }

        @Override
        public @Nullable RenderLayer getStaticRenderLayer(Identifier texture) {
            return RenderLayer.getCutout();
        }
    },
    TRANSLUCENT {
        @Override
        public RenderLayer getLiveRenderLayer(Identifier texture) {
            return RenderLayer.getEntityTranslucent(texture);
        }

        @Override
        public @Nullable RenderLayer getStaticRenderLayer(Identifier texture) {
            return RenderLayer.getTranslucent();
        }
    };

    public abstract RenderLayer getLiveRenderLayer(Identifier texture);

    public abstract @Nullable RenderLayer getStaticRenderLayer(Identifier texture);
}

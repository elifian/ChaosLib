package dev.elifian.chaoslib.common.api.model.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.model.AnimatedBoneSelection;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//#endif

@ClientOnly
@ChaosApi.Since("2.2.0")
public final class GeoBoneMaterialLayer {
    private final String name;
    private final AnimatedBoneSelection liveBones;
    private final GeoBoneMaterial material;
    private final @Nullable ResourceLocation liveTexture;
    private final ToIntFunction<GeoAnimatable> liveColorResolver;
    private final ToDoubleFunction<GeoAnimatable> liveOpacityResolver;
    private final float liveColorTransitionRate;
    private final boolean liveRequiresTranslucentLayer;

    private GeoBoneMaterialLayer(Builder builder) {
        this.name = builder.name;
        this.liveBones = builder.liveBones;
        this.material = builder.material;
        this.liveTexture = builder.liveTexture;
        this.liveColorResolver = builder.liveColorResolver;
        this.liveOpacityResolver = builder.liveOpacityResolver;
        this.liveColorTransitionRate = builder.liveColorTransitionRate;
        this.liveRequiresTranslucentLayer = builder.liveRequiresTranslucentLayer || builder.material == GeoBoneMaterial.TRANSLUCENT;
    }

    public static Builder builder(String name, AnimatedBoneSelection liveBones, GeoBoneMaterial material) {
        return new Builder(name, liveBones, material);
    }

    public static GeoBoneMaterialLayer of(String name, AnimatedBoneSelection liveBones, GeoBoneMaterial material) {
        return builder(name, liveBones, material).build();
    }


    public static GeoBoneMaterialLayer cutout(String name, AnimatedBoneSelection liveBones) {
        return of(name, liveBones, GeoBoneMaterial.CUTOUT);
    }

    public static GeoBoneMaterialLayer translucent(String name, AnimatedBoneSelection liveBones) {
        return of(name, liveBones, GeoBoneMaterial.TRANSLUCENT);
    }

    public static GeoBoneMaterialLayer solid(String name, AnimatedBoneSelection liveBones) {
        return of(name, liveBones, GeoBoneMaterial.SOLID);
    }


    public String getName() {
        return this.name;
    }

    public AnimatedBoneSelection getLiveBones() {
        return this.liveBones;
    }


    public GeoBoneMaterial getMaterial() {
        return this.material;
    }

    public @Nullable ResourceLocation getLiveTexture() {
        return this.liveTexture;
    }

    public RenderType getLiveRenderLayer(ResourceLocation texture) {
//#if MC >= 26.3
        //$$ return this.liveRequiresTranslucentLayer ? RenderTypes.entityTranslucent(texture) : this.material.getLiveRenderLayer(texture);
//#else
        return this.liveRequiresTranslucentLayer ? RenderType.entityTranslucent(texture) : this.material.getLiveRenderLayer(texture);
//#endif
    }

    public int getLiveColor(GeoAnimatable animatable) {
        int color = this.liveColorResolver.applyAsInt(animatable);
        float opacity = (float) this.liveOpacityResolver.applyAsDouble(animatable);
        return GeoRenderColor.multiplyAlpha(color, opacity);
    }

    public float getLiveColorTransitionRate() {
        return this.liveColorTransitionRate;
    }


    public static final class Builder {
        private final String name;
        private final AnimatedBoneSelection liveBones;
        private final GeoBoneMaterial material;
        private @Nullable ResourceLocation liveTexture;
        private ToIntFunction<GeoAnimatable> liveColorResolver = animatable -> 0xFFFFFFFF;
        private ToDoubleFunction<GeoAnimatable> liveOpacityResolver = animatable -> 1.0d;
        private float liveColorTransitionRate;
        private boolean liveRequiresTranslucentLayer;

        private Builder(String name, AnimatedBoneSelection liveBones, GeoBoneMaterial material) {
            this.name = Objects.requireNonNull(name, "name");
            this.liveBones = Objects.requireNonNull(liveBones, "liveBones");
            this.material = Objects.requireNonNull(material, "material");
        }


        public Builder liveTexture(ResourceLocation texture) {
            this.liveTexture = Objects.requireNonNull(texture, "texture");
            return this;
        }


        public Builder liveColor(int color) {
            this.liveColorResolver = animatable -> color;
            this.liveRequiresTranslucentLayer |= ((color >>> 24) & 0xFF) < 255;
            return this;
        }

        public Builder liveTint(int color) {
            return this.liveColor(color);
        }

        public Builder liveColor(ToIntFunction<GeoAnimatable> resolver) {
            this.liveColorResolver = Objects.requireNonNull(resolver, "resolver");
            this.liveRequiresTranslucentLayer = true;
            return this;
        }

        public Builder liveTint(ToIntFunction<GeoAnimatable> resolver) {
            return this.liveColor(resolver);
        }

        public Builder liveTranslucent() {
            this.liveRequiresTranslucentLayer = true;
            return this;
        }

        public Builder liveColorTransition(float transitionRate) {
            if (!Float.isFinite(transitionRate) || transitionRate < 0.0f) {
                throw new IllegalArgumentException("live color transition rate must be finite and non-negative");
            }

            this.liveColorTransitionRate = transitionRate;
            return this;
        }

        public Builder liveAlpha(float alpha) {
            return this.liveOpacity(alpha);
        }

        public Builder liveOpacity(float opacity) {
            if (!Float.isFinite(opacity) || opacity < 0.0f || opacity > 1.0f) {
                throw new IllegalArgumentException("live opacity must be finite and between 0 and 1");
            }

            this.liveOpacityResolver = animatable -> opacity;
            this.liveRequiresTranslucentLayer |= opacity < 1.0f;
            return this;
        }

        public Builder liveOpacity(ToDoubleFunction<GeoAnimatable> resolver) {
            this.liveOpacityResolver = Objects.requireNonNull(resolver, "resolver");
            this.liveRequiresTranslucentLayer = true;
            return this;
        }


        public GeoBoneMaterialLayer build() {
            return new GeoBoneMaterialLayer(this);
        }
    }
}

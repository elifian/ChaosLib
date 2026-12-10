package dev.elifian.chaoslib.common.api.shader;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSources;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * GLSL effect compiled into the ChaosEngine instanced program: retained mobs and blocks sharing one effect stay one
 * indirect draw, and each instance passes its own four float parameters.
 *
 * Vertex hook: void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time). Edits position, normal, uv
 * and color, reads bone, in model space (1 unit = 1 block, origin at the pivot), after the animation pose and before
 * the instance transform.
 *
 * Fragment hook: void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time). Edits color, uv,
 * normal and emissive, reads bone and mask, after texture and tint sampling and before lighting and fog; may discard.
 * emissive (default 0) blends the lit colour towards the unlit texture colour, 1 makes the pixel glow.
 *
 * time is the engine clock in seconds. bone is the index from {@link #boneIndex}. mask is the {@link Builder#mask}
 * texture at the pixel's UV, or vec4(0) without one. Prefix helper names declared next to the hooks so they do not
 * clash with engine names.
 *
 * Under a ChaosShaderPackRenderer mobs and blocks run the hooks inside the pack program and emissive marks pixels
 * self-lit on the pack surface. Mobs whose pack program cannot host the effect use {@link Builder#fallbackTint}.
 *
 * Effects are compared by identity: create each one once and keep it in a constant.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosShaderEffect {
    /** Tint that leaves the model unchanged. */
    public static final int NO_TINT = 0xFFFFFFFF;

    private final ResourceLocation id;
    private final @Nullable String vertexSource;
    private final @Nullable String fragmentSource;
    private final boolean translucent;
    private final boolean opaque;
    private final boolean outline;
    private final @Nullable FallbackTint fallbackTint;
    private final @Nullable ResourceLocation maskTexture;
    private final @Nullable ResourceLocation glintTexture;
    private final boolean emissive;
    private final boolean blockShading;

    private ChaosShaderEffect(Builder builder) {
        this.id = builder.id;
        this.vertexSource = builder.vertexSource;
        this.fragmentSource = builder.fragmentSource;
        this.translucent = builder.translucent;
        this.opaque = builder.opaque && !builder.translucent;
        this.outline = builder.outline && !builder.translucent;
        this.fallbackTint = builder.fallbackTint;
        this.maskTexture = builder.maskTexture;
        this.glintTexture = builder.glintTexture;
        this.emissive = builder.emissive && builder.fragmentSource != null;
        this.blockShading = builder.blockShading;
    }

    public static Builder builder(ResourceLocation id) {
        return new Builder(id);
    }

    /**
     * Reads assets/namespace/path from the classpath and resolves #include "relative/file.glsl" lines, for
     * {@link Builder#vertex} and {@link Builder#fragment}.
     */
    public static String glsl(ResourceLocation location) {
        return ChaosGpuShaderSources.load("assets/" + location.getNamespace() + "/" + location.getPath());
    }

    /**
     * Bone value the hooks see for the named bone: its position in a pre-order walk of the model's bones (parent
     * before children, siblings in file order), or -1 if there is no such bone. Resolve it once per model and pass
     * it to the hook through the parameters.
     */
    public static int boneIndex(BakedGeoModel model, String boneName) {
        int[] counter = {0};
        return findBone(model.topLevelBones(), boneName, counter);
    }

    private static int findBone(List<GeoBone> bones, String boneName, int[] counter) {
        for (GeoBone bone : bones) {
            int index = counter[0]++;
            if (bone.getName().equals(boneName)) return index;
            int found = findBone(bone.getChildBones(), boneName, counter);
            if (found >= 0) return found;
        }
        return -1;
    }

    public ResourceLocation id() {
        return this.id;
    }

    /** Source defining chaosEffectVertex, null when the effect leaves vertices alone. */
    public @Nullable String vertexSource() {
        return this.vertexSource;
    }

    /** Source defining chaosEffectFragment, null when the effect leaves pixels alone. */
    public @Nullable String fragmentSource() {
        return this.fragmentSource;
    }

    /** Whether instances using this effect are drawn with blending, needed when the hook lowers alpha. */
    public boolean translucent() {
        return this.translucent;
    }

    /** Whether instances keep transparent texels, see {@link Builder#opaque}. */
    @ChaosApi.Since("3.1.0")
    @ChaosApi.Experimental
    public boolean opaque() {
        return this.opaque;
    }

    /** Whether instances draw as the game's outline render type, see {@link Builder#outline}. */
    @ChaosApi.Since("3.1.0")
    @ChaosApi.Experimental
    public boolean outline() {
        return this.outline;
    }

    /** Whether the fragment hook sets f.emissive, see {@link Builder#emissive}. */
    public boolean emissive() {
        return this.emissive;
    }

    /** Texture sampled into f.mask, null when the effect has none. */
    public @Nullable ResourceLocation maskTexture() {
        return this.maskTexture;
    }

    /** The {@link Builder#glint} texture, or null for an effect without a glint. */
    @ChaosApi.Since("3.1.0")
    @ChaosApi.Experimental
    public @Nullable ResourceLocation glintTexture() {
        return this.glintTexture;
    }

    /** Whether instances are lit like Flywheel block parts, see {@link Builder#blockShading}. */
    @ChaosApi.Since("3.0.0")
    @ChaosApi.Experimental
    public boolean blockShading() {
        return this.blockShading;
    }

    /** Parameters for one instance. */
    public Applied with(float x, float y, float z, float w) {
        return new Applied(this, x, y, z, w);
    }

    /** Parameters for one instance, unused components zero. */
    public Applied with(float x) {
        return new Applied(this, x, 0.0f, 0.0f, 0.0f);
    }

    /**
     * RGBA8 tint multiplied into the model when the GLSL cannot run (shader pack active), or
     * {@link #NO_TINT} when the effect has no vanilla approximation.
     */
    public int fallbackTint(Applied applied, float time) {
        return this.fallbackTint == null ? NO_TINT : this.fallbackTint.tint(applied.x(), applied.y(), applied.z(), applied.w(), time);
    }

    @Override
    public String toString() {
        return "ChaosShaderEffect[" + this.id + "]";
    }

    /** An effect bound to one instance's parameters, which the hooks receive as params. */
    public record Applied(ChaosShaderEffect effect, float x, float y, float z, float w) {
        public Applied {
            Objects.requireNonNull(effect, "effect");
        }
    }

    /** Vanilla approximation of an effect for one set of parameters, evaluated every frame. */
    @FunctionalInterface
    public interface FallbackTint {
        /**
         * @param time the same engine clock in seconds the GLSL hooks receive
         * @return RGBA8 tint multiplied into the whole model
         */
        int tint(float x, float y, float z, float w, float time);
    }

    public static final class Builder {
        private final ResourceLocation id;
        private @Nullable String vertexSource;
        private @Nullable String fragmentSource;
        private boolean translucent;
        private boolean opaque;
        private boolean outline;
        private @Nullable FallbackTint fallbackTint;
        private @Nullable ResourceLocation maskTexture;
        private @Nullable ResourceLocation glintTexture;
        private boolean emissive;
        private boolean blockShading;

        private Builder(ResourceLocation id) {
            this.id = Objects.requireNonNull(id, "id");
        }

        /** GLSL defining chaosEffectVertex. */
        public Builder vertex(String source) {
            this.vertexSource = Objects.requireNonNull(source, "source");
            return this;
        }

        /** GLSL defining chaosEffectFragment. */
        public Builder fragment(String source) {
            this.fragmentSource = Objects.requireNonNull(source, "source");
            return this;
        }

        /** Draws instances of this effect with blending, for hooks that output alpha below 1. */
        public Builder translucent() {
            this.translucent = true;
            return this;
        }

        /**
         * Draws instances of this effect as entitySolid draws, without the alpha cutoff: transparent texels keep their
         * colour, as on vanilla beds and bells. A shader pack draws them with its solid entity program. Ignored with
         * {@link #translucent}.
         */
        @ChaosApi.Since("3.1.0")
        @ChaosApi.Experimental
        public Builder opaque() {
            this.opaque = true;
            return this;
        }

        /**
         * Draws instances of this effect as RenderType.outline draws: the flat silhouette of every texel with alpha, in
         * the vertex colour, without depth test or culling, into the target the game gives that render type, also with a
         * shader pack. On 1.20.1 and 1.21.1 that is the entity outline target: 1.21.1 lays it over every frame, 1.20.1
         * only while a glowing entity is on screen, and both post-process it into glowing edges then. On 26.3 that is
         * the main target, over the level's solid and translucent geometry. Ignored with {@link #translucent}.
         */
        @ChaosApi.Since("3.1.0")
        @ChaosApi.Experimental
        public Builder outline() {
            this.outline = true;
            return this;
        }

        /** Tint used instead of the GLSL while a shader pack is active. */
        public Builder fallbackTint(FallbackTint fallbackTint) {
            this.fallbackTint = Objects.requireNonNull(fallbackTint, "fallbackTint");
            return this;
        }

        /**
         * Texture sampled at each pixel's UV into f.mask, laid out like the model texture: paint what the hook
         * should react to, for example glowing parts in the alpha channel.
         */
        public Builder mask(ResourceLocation texture) {
            this.maskTexture = Objects.requireNonNull(texture, "texture");
            return this;
        }

        /**
         * Lays a texture of the model's layout over it wherever its alpha reaches 0.1, lit as the model, and the moving
         * enchantment glint of an armour layer over those texels, as an enchanted armour layer draws: Entity Texture
         * Features' _enchant textures. The overlay applies after the fragment hook and before the alpha cutoff; the glint
         * adds after lighting and fog, at the player's glint speed and strength. Without a shader pack only.
         */
        @ChaosApi.Since("3.1.0")
        @ChaosApi.Experimental
        public Builder glint(ResourceLocation texture) {
            this.glintTexture = Objects.requireNonNull(texture, "texture");
            return this;
        }

        /**
         * Declares that the fragment hook sets f.emissive. Only such effects get the extra glowing-entity draw under
         * a shader pack; without a pack the flag changes nothing.
         */
        public Builder emissive() {
            this.emissive = true;
            return this;
        }

        /**
         * Lights instances like terrain and Flywheel block parts: the filtered lightmap sampled between texels instead of
         * the texel entities fetch. Without a shader pack only; packs light by their own rules.
         */
        @ChaosApi.Since("3.0.0")
        @ChaosApi.Experimental
        public Builder blockShading() {
            this.blockShading = true;
            return this;
        }

        public ChaosShaderEffect build() {
            if (this.vertexSource == null && this.fragmentSource == null) {
                throw new IllegalStateException("Shader effect " + this.id + " defines neither hook");
            }
            return ChaosShaderEffects.register(new ChaosShaderEffect(this));
        }
    }
}

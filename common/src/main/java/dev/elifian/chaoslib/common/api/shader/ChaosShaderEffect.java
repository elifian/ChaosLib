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
 * GLSL effect compiled into the ChaosEngine instanced program: retained mobs and blocks using one effect stay one
 * indirect draw, and each instance passes its own four float parameters.
 *
 * The vertex hook, void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time), edits position,
 * normal, uv, color and reads bone, in model space (1 unit = 1 block, origin at the pivot) after the animation pose
 * and before the instance transform. The fragment hook, void chaosEffectFragment(inout ChaosEffectFragment f,
 * vec4 params, float time), edits color, uv, normal and emissive and reads bone and mask, after texture and tint
 * sampling and before lighting and fog; it may discard. time is the engine clock in seconds. emissive (default 0)
 * blends the lit colour towards the unlit texture colour, 1 makes the pixel glow. bone is the index from
 * {@link #boneIndex}. mask is the {@link Builder#mask} texture at the pixel's UV, or vec4(0) without one. Prefix
 * helper names declared next to the hooks so they do not clash with engine names.
 *
 * Under a shader pack mobs run the hooks inside the pack's entity program. Under Iris, pixels with emissive above 0
 * are drawn again through the pack's glowing-entity program, like vanilla spider eyes, and mobs whose pack program
 * cannot host the effect use {@link Builder#fallbackTint} instead. Under a ChaosShaderPackRenderer emissive marks
 * pixels self-lit on the pack surface, and blocks run the fragment hook there too. Blocks under Iris, and block
 * vertex hooks under any pack, draw without the effect.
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
    private final @Nullable FallbackTint fallbackTint;
    private final @Nullable ResourceLocation maskTexture;
    private final boolean emissive;

    private ChaosShaderEffect(Builder builder) {
        this.id = builder.id;
        this.vertexSource = builder.vertexSource;
        this.fragmentSource = builder.fragmentSource;
        this.translucent = builder.translucent;
        this.fallbackTint = builder.fallbackTint;
        this.maskTexture = builder.maskTexture;
        this.emissive = builder.emissive && builder.fragmentSource != null;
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
            if (bone.getName().equals(boneName)) {
                return index;
            }
            int found = findBone(bone.getChildBones(), boneName, counter);
            if (found >= 0) {
                return found;
            }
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

    /** Whether the fragment hook sets f.emissive, see {@link Builder#emissive}. */
    public boolean emissive() {
        return this.emissive;
    }

    /** Texture sampled into f.mask, null when the effect has none. */
    public @Nullable ResourceLocation maskTexture() {
        return this.maskTexture;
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
        return this.fallbackTint == null
                ? NO_TINT
                : this.fallbackTint.tint(applied.x(), applied.y(), applied.z(), applied.w(), time);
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
        private @Nullable FallbackTint fallbackTint;
        private @Nullable ResourceLocation maskTexture;
        private boolean emissive;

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
         * Declares that the fragment hook sets f.emissive. Only such effects get the extra glowing-entity draw under
         * a shader pack; without a pack the flag changes nothing.
         */
        public Builder emissive() {
            this.emissive = true;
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

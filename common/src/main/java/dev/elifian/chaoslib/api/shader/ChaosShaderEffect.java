package dev.elifian.chaoslib.api.shader;

import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.cache.object.GeoBone;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderSources;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * A GLSL effect the ChaosEngine compiles into its instanced draw program, applied to retained mobs and
 * blocks without leaving the instanced path: every instance using the same effect is still one indirect
 * draw, and each instance feeds the effect its own four float parameters.
 *
 * <p>An effect supplies one or both hook functions. The vertex hook runs in model space (blocks, 1 unit =
 * 1 block, origin at the model pivot) after the animation pose and before the instance is rotated and
 * placed in the world; the fragment hook runs after the texture and tint are sampled and before lighting
 * and fog:
 *
 * <pre>{@code
 * struct ChaosEffectVertex   { vec3 position; vec3 normal; vec2 uv; vec4 color; int bone; };
 * struct ChaosEffectFragment { vec4 color; vec2 uv; vec3 normal; float emissive; int bone; vec4 mask; };
 *
 * void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) { ... }
 * void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) { ... }
 * }</pre>
 *
 * {@code time} is the engine clock in seconds. {@code emissive} (default {@code 0}) blends the lit colour
 * towards the unlit texture colour, i.e. {@code 1} makes the pixel glow; the fragment hook may
 * {@code discard}. {@code bone} is the index of the bone the vertex belongs to, in the model's pre-order
 * bone walk (see {@link #boneIndex}). {@code mask} is the {@link Builder#mask mask texture} sampled at the
 * pixel's UV, or {@code vec4(0)} when the effect has none. Helper functions and constants may be declared
 * next to the hook, prefixed to avoid clashing with the engine's own names.
 *
 * <p>With a shader pack active, mobs run the same hooks inside the pack's entity program; the pack does
 * its own lighting, so pixels with {@code emissive > 0} are drawn a second time through the pack's
 * glowing-entity (eyes) program, the way vanilla draws spider eyes. When the pack's program cannot host
 * the effect, mobs fall back to {@link Builder#fallbackTint}, re-evaluated every frame so it can animate.
 * Blocks draw without the effect under a shader pack.
 *
 * <p>Instances are compared by identity; create each effect once and keep it in a constant.
 */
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
     * Reads a GLSL file from {@code assets/<namespace>/<path>} on the classpath, resolving
     * {@code #include "relative/file.glsl"} lines, for {@link Builder#vertex} / {@link Builder#fragment}.
     */
    public static String glsl(ResourceLocation location) {
        return ChaosGpuShaderSources.load("assets/" + location.getNamespace() + "/" + location.getPath());
    }

    /**
     * The {@code bone} value the hooks see for the bone named {@code boneName}: its position in a pre-order
     * walk of {@code model}'s bones (parent before children, siblings in file order), or {@code -1} if the
     * model has no such bone. Resolve it once per model and pass it to the hook through the parameters.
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

    /** Source defining {@code chaosEffectVertex}, or {@code null} when the effect leaves vertices alone. */
    public @Nullable String vertexSource() {
        return this.vertexSource;
    }

    /** Source defining {@code chaosEffectFragment}, or {@code null} when the effect leaves pixels alone. */
    public @Nullable String fragmentSource() {
        return this.fragmentSource;
    }

    /** Whether instances using this effect are drawn with blending, needed when the hook lowers alpha. */
    public boolean translucent() {
        return this.translucent;
    }

    /** Whether the fragment hook sets {@code f.emissive}; see {@link Builder#emissive}. */
    public boolean emissive() {
        return this.emissive;
    }

    /** Texture sampled into {@code f.mask}, or {@code null} when the effect has none. */
    public @Nullable ResourceLocation maskTexture() {
        return this.maskTexture;
    }

    /** Whether the fragment hook can make pixels glow, so a shader pack needs the extra glowing pass. */
    public boolean emits() {
        return this.fragmentSource != null && this.fragmentSource.contains("emissive");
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

    /** An effect bound to one instance's parameters, exposed to the hooks as {@code params}. */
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

        /** GLSL defining {@code void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time)}. */
        public Builder vertex(String source) {
            this.vertexSource = Objects.requireNonNull(source, "source");
            return this;
        }

        /** GLSL defining {@code void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time)}. */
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
         * Texture sampled at each pixel's UV into {@code f.mask}, laid out like the model's own texture:
         * paint what the hook should react to (for example glowing parts in the alpha channel).
         */
        public Builder mask(ResourceLocation texture) {
            this.maskTexture = Objects.requireNonNull(texture, "texture");
            return this;
        }

        /**
         * Declares that the fragment hook sets {@code f.emissive}. Only such effects get the extra
         * glowing-entity draw under a shader pack; without a pack the flag changes nothing.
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

package dev.elifian.chaoslib.common.api.shader;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry of {@link ChaosShaderEffect}s by id, so data-driven appearances can name them, plus the
 * built-in effects. Every effect built through {@link ChaosShaderEffect.Builder#build} is registered.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosShaderEffects {
    private static final Map<ResourceLocation, ChaosShaderEffect> EFFECTS = new ConcurrentHashMap<>();

    /** x: strength 0-1, 1 draws the texture at full brightness regardless of light. */
    public static final ChaosShaderEffect GLOW = ChaosShaderEffect.builder(ChaosLib.id("glow"))
            .fragment(ChaosShaderEffect.glsl(ChaosLib.id("shaders/effect/glow.glsl")))
            .emissive()
            .build();

    /**
     * x: strength 0-1, y: index of the bone that glows, from {@link ChaosShaderEffect#boneIndex}. Its children have
     * their own indices and do not glow.
     */
    public static final ChaosShaderEffect GLOW_BONE = ChaosShaderEffect.builder(ChaosLib.id("glow_bone"))
            .fragment(ChaosShaderEffect.glsl(ChaosLib.id("shaders/effect/glow_bone.glsl")))
            .emissive()
            .build();

    /** xyz: overlay colour, w: strength 0-1. */
    public static final ChaosShaderEffect COLOR_OVERLAY = ChaosShaderEffect.builder(ChaosLib.id("color_overlay"))
            .fragment(ChaosShaderEffect.glsl(ChaosLib.id("shaders/effect/color_overlay.glsl")))
            .fallbackTint((r, g, b, strength, time) -> {
                float s = Math.max(0.0f, Math.min(1.0f, strength));
                return channel(1.0f + (r - 1.0f) * s) << 24
                        | channel(1.0f + (g - 1.0f) * s) << 16
                        | channel(1.0f + (b - 1.0f) * s) << 8
                        | 0xFF;
            })
            .build();

    /** x: progress 0-1, 1 fully gone; yzw: colour of the burning edge. */
    public static final ChaosShaderEffect DISSOLVE = ChaosShaderEffect.builder(ChaosLib.id("dissolve"))
            .fragment(ChaosShaderEffect.glsl(ChaosLib.id("shaders/effect/dissolve.glsl")))
            .build();

    /** x: amplitude in blocks, y: waves per block of height, z: radians per second. */
    public static final ChaosShaderEffect WAVE = ChaosShaderEffect.builder(ChaosLib.id("wave"))
            .vertex(ChaosShaderEffect.glsl(ChaosLib.id("shaders/effect/wave.glsl")))
            .build();

    /**
     * x: strength 0-1, y: colour cycles per second, z: hue bands across the texture, 0 for the whole model at once.
     * Under a shader pack the whole model cycles one hue at a time, since a model tint cannot draw bands.
     */
    public static final ChaosShaderEffect RAINBOW = ChaosShaderEffect.builder(ChaosLib.id("rainbow"))
            .fragment(ChaosShaderEffect.glsl(ChaosLib.id("shaders/effect/rainbow.glsl")))
            .fallbackTint((strength, speed, bands, unused, time) -> {
                float s = Math.max(0.0f, Math.min(1.0f, strength));
                float hue = time * speed;
                hue -= (float) Math.floor(hue);
                return channel(1.0f + (hueChannel(hue) - 1.0f) * s) << 24
                        | channel(1.0f + (hueChannel(hue + 2.0f / 3.0f) - 1.0f) * s) << 16
                        | channel(1.0f + (hueChannel(hue + 1.0f / 3.0f) - 1.0f) * s) << 8
                        | 0xFF;
            })
            .build();

    private ChaosShaderEffects() {
    }

    /**
     * Effect where each pixel glows by the mask alpha, painted over the model's UV layout, times x: strength 0-1.
     * Works under shader packs through their glowing-entity program. Create one per mask, in a constant.
     */
    public static ChaosShaderEffect glowMask(ResourceLocation id, ResourceLocation mask) {
        return ChaosShaderEffect.builder(id)
                .fragment(ChaosShaderEffect.glsl(ChaosLib.id("shaders/effect/glow_mask.glsl")))
                .emissive()
                .mask(mask)
                .build();
    }

    static ChaosShaderEffect register(ChaosShaderEffect effect) {
        ChaosShaderEffect previous = EFFECTS.putIfAbsent(effect.id(), effect);
        if (previous != null) {
            throw new IllegalStateException("Duplicate shader effect id " + effect.id());
        }
        return effect;
    }

    /** Every effect registered so far, built-in ones included. */
    public static Collection<ChaosShaderEffect> all() {
        return List.copyOf(EFFECTS.values());
    }

    public static @Nullable ChaosShaderEffect get(ResourceLocation id) {
        return EFFECTS.get(id);
    }

    private static float hueChannel(float hue) {
        float wrapped = hue - (float) Math.floor(hue);
        return Math.max(0.0f, Math.min(1.0f, Math.abs(wrapped * 6.0f - 3.0f) - 1.0f));
    }

    private static int channel(float value) {
        return Math.round(Math.max(0.0f, Math.min(1.0f, value)) * 255.0f);
    }
}

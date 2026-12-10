#version 430 core

#include "effect_api.glsl"
#include "/assets/minecraft/shaders/include/chaos_colored_light.glsl"
#include "glint.glsl"

// What vanilla_surface.glsl's end gateway samples; a shader pack host defines the same names to its own inputs.
#define CHAOS_SURFACE_SKY Sampler0
#define CHAOS_SURFACE_PORTAL ChaosEffectMask
#define CHAOS_SURFACE_SCREEN_SIZE ScreenSize
#define CHAOS_SURFACE_GAME_TIME GameTime
uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
uniform sampler2D ChaosEffectMask;
uniform int ChaosEffectHasMask;

uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float AlphaCutoff;
uniform vec2 Shading;
uniform float EngineTime;
uniform vec3 Light0Direction;
uniform vec3 Light1Direction;
uniform ivec3 ColoredLightVolumeOffset;
uniform ivec3 ColoredLightVolumeSize;
uniform samplerBuffer ColoredLightVolumeSampler;
uniform vec3 CameraFrac;
uniform ivec3 CameraBlock;
uniform vec2 ScreenSize;
// Vanilla's GameTime: the day fraction of the level clock.
uniform float GameTime;
// @chaos_effect_hook

// The scene defines CHAOS_GLINT in front of the hook for an effect with a glint texture.
#ifdef CHAOS_GLINT
uniform sampler2D ChaosGlint;
uniform sampler2D ChaosGlintOverlay;
// x, y: the glint texture's scroll, as vanilla's glint texturing computes it from the clock; z: glint strength; w: scale.
uniform vec4 ChaosGlintParams;
#endif

in vec2 vTexCoord;
flat in vec4 vEffectParams;
flat in int vBone;
in vec4 vColor;
flat in ivec2 vLightCoord;
in float vFogDistance;
in vec3 vNormal;
flat in vec4 vOverlay;
in vec3 vRelative;

out vec4 fragColor;

vec4 chaosColorLevels(vec3 normal) {
    if (ColoredLightVolumeSize.x <= 0 || vLightCoord.x == 0) {
        return vec4(0.0);
    }
    return chaos_sampleColorVolume(ColoredLightVolumeSampler, CameraBlock - ColoredLightVolumeOffset,
            ColoredLightVolumeSize, CameraBlock, CameraFrac + vRelative, normal);
}

#ifdef CHAOS_BLOCK_SHADING
// Terrain and Flywheel sample the filtered lightmap at level / 16, which lands between two texels (full light reads half
// of level 14), so block parts take the same blend; entity shaders fetch the texel itself.
vec3 chaosLightmapTexel(ivec2 coord) {
    return texture(Sampler2, clamp(vec2(coord) / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0))).rgb;
}
#else
vec3 chaosLightmapTexel(ivec2 coord) {
    return texelFetch(Sampler2, coord, 0).rgb;
}
#endif

vec3 chaosLightmap(vec4 levels) {
    vec3 vanilla = chaosLightmapTexel(vLightCoord);
    if (levels.a <= 0.0) {
        return vanilla;
    }
    vec3 sky = chaosLightmapTexel(ivec2(0, vLightCoord.y));
    return chaos_coloredLight(vanilla, sky, vec3(1.0), levels);
}

void main() {
    vec4 texel = texture(Sampler0, vTexCoord) * vColor;
#ifdef CHAOS_OUTLINE
    // rendertype_outline.fsh: every texel with alpha in the vertex colour, unlit and without fog.
    if (texel.a == 0.0) {
        discard;
    }
    fragColor = vec4(vColor.rgb, 1.0);
    return;
#endif
    texel.rgb = mix(texel.rgb, vOverlay.rgb, vOverlay.a);

    ChaosEffectFragment effectFragment = ChaosEffectFragment(texel, vTexCoord, normalize(vNormal), 0.0, vBone,
            ChaosEffectHasMask != 0 ? texture(ChaosEffectMask, vTexCoord) : vec4(0.0));
    chaosEffectFragment(effectFragment, vEffectParams, EngineTime);
    texel = effectFragment.color;
#ifdef CHAOS_GLINT
    // Entity Texture Features draws the enchanted layer with armorCutoutNoCull in front of the model, so it covers
    // the model and its glow wherever it passes that type's 0.1 cutoff.
    vec4 enchant = texture(ChaosGlintOverlay, vTexCoord);
    bool enchanted = enchant.a >= 0.1;
    if (enchanted) {
        texel = vec4(enchant.rgb * vColor.rgb, enchant.a);
        effectFragment.emissive = 0.0;
    }
#endif
#ifndef CHAOS_OPAQUE
    // entitySolid, which beds and bells draw with, keeps every texel.
    if (texel.a < AlphaCutoff) {
        discard;
    }
#endif

    vec3 normal = normalize(effectFragment.normal);
    // ChaosRetainedRenderSettings holds the directions unnormalized (0.2, 1, -0.7); vanilla's minecraft_mix_light gets them normalized.
    // Flywheel's default block material (CardinalLightingMode.ENTITY) shades block parts this way too, not by terrain's face shade.
    float light0 = max(dot(normal, normalize(Light0Direction)), 0.0);
    float light1 = max(dot(normal, normalize(Light1Direction)), 0.0);
#ifdef CHAOS_UNSHADED
    float diffuse = 1.0;
#else
    float diffuse = min(1.0, Shading.x + Shading.y * (light0 + light1));
#endif

    vec4 levels = chaosColorLevels(normalize(vNormal));
    vec3 surface = levels.a > 0.0 ? chaos_coloredSurface(texel.rgb, levels, chaos_coloredSurfaceTint) : texel.rgb;
#ifdef CHAOS_SHADED_GLOW
    // Entity Texture Features draws its emissive layer at full light with entity shading, not unshaded.
    vec3 glow = texel.rgb * diffuse * chaosLightmapTexel(ivec2(15, 15));
#else
    vec3 glow = texel.rgb;
#endif
    vec3 shaded = mix(surface * chaosLightmap(levels) * diffuse, glow, clamp(effectFragment.emissive, 0.0, 1.0));

    float fogFactor = clamp((vFogDistance - FogStart) / max(FogEnd - FogStart, 1.0e-4), 0.0, 1.0);
    fragColor = vec4(mix(shaded, FogColor.rgb, fogFactor * FogColor.a), texel.a);
#ifdef CHAOS_GLINT
    // glint.fsh drawn over the enchanted layer: its texels under 0.1 alpha are cut, the rest fade out from the fog start
    // and add their own square (blend SRC_COLOR, ONE); the framebuffer alpha stays.
    if (enchanted) {
        // linear_fog_fade, whose ends stay defined when the fog is off and its start passes its end
        float fade = vFogDistance <= FogStart ? 1.0 : vFogDistance >= FogEnd ? 0.0 : smoothstep(FogEnd, FogStart, vFogDistance);
        vec3 added = chaosGlint(ChaosGlint, vTexCoord, ChaosGlintParams) * fade;
        fragColor.rgb += added * added;
    }
#endif
}

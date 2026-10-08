#version 430 core

#include "effect_api.glsl"
#include "/assets/minecraft/shaders/include/chaos_colored_light.glsl"
// @chaos_effect_hook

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

int chaosLightVolumeIndex(ivec3 world, ivec3 size) {
    ivec3 sections = size >> 4;
    ivec3 ring = ((world >> 4) + sections * 262144) % sections;
    ivec3 inner = world & 15;
    return ((ring.y + sections.y * (ring.x + sections.x * ring.z)) << 12) | inner.x | (inner.z << 4) | (inner.y << 8);
}

vec4 chaosColorAt(ivec3 voxel) {
    if (any(lessThan(voxel, ivec3(0))) || any(greaterThanEqual(voxel, ColoredLightVolumeSize))) {
        return vec4(0.0);
    }
    return texelFetch(ColoredLightVolumeSampler, chaosLightVolumeIndex(
            voxel + CameraBlock - ColoredLightVolumeOffset, ColoredLightVolumeSize));
}

vec4 chaosSampleColorLight(vec3 normal) {
    vec3 local = vec3(ColoredLightVolumeOffset) + CameraFrac + vRelative + normal * 0.501 - vec3(0.5);
    ivec3 base = ivec3(floor(local));
    vec3 weight = fract(local);
    vec4 lower = mix(chaosColorAt(base), chaosColorAt(base + ivec3(1, 0, 0)), weight.x);
    vec4 upper = mix(chaosColorAt(base + ivec3(0, 1, 0)), chaosColorAt(base + ivec3(1, 1, 0)), weight.x);
    vec4 near = mix(lower, upper, weight.y);
    lower = mix(chaosColorAt(base + ivec3(0, 0, 1)), chaosColorAt(base + ivec3(1, 0, 1)), weight.x);
    upper = mix(chaosColorAt(base + ivec3(0, 1, 1)), chaosColorAt(base + ivec3(1, 1, 1)), weight.x);
    return mix(near, mix(lower, upper, weight.y), weight.z);
}

vec4 chaosColorLevels(vec3 normal) {
    if (ColoredLightVolumeSize.x <= 0 || vLightCoord.x == 0) {
        return vec4(0.0);
    }
    return chaosSampleColorLight(normal);
}

vec3 chaosLightmap(vec4 levels) {
    vec3 vanilla = texelFetch(Sampler2, vLightCoord, 0).rgb;
    if (levels.a <= 0.0) {
        return vanilla;
    }
    vec3 sky = texelFetch(Sampler2, ivec2(0, vLightCoord.y), 0).rgb;
    return chaos_coloredLight(vanilla, sky, vec3(1.0), levels);
}

void main() {
    vec4 texel = texture(Sampler0, vTexCoord) * vColor;
    texel.rgb = mix(texel.rgb, vOverlay.rgb, vOverlay.a);

    ChaosEffectFragment effectFragment = ChaosEffectFragment(texel, vTexCoord, normalize(vNormal), 0.0, vBone,
            ChaosEffectHasMask != 0 ? texture(ChaosEffectMask, vTexCoord) : vec4(0.0));
    chaosEffectFragment(effectFragment, vEffectParams, EngineTime);
    texel = effectFragment.color;
    if (texel.a < AlphaCutoff) {
        discard;
    }

    vec3 normal = normalize(effectFragment.normal);
    float light0 = max(dot(normal, Light0Direction), 0.0);
    float light1 = max(dot(normal, Light1Direction), 0.0);
    float diffuse = min(1.0, Shading.x + Shading.y * (light0 + light1));

    vec4 levels = chaosColorLevels(normalize(vNormal));
    vec3 surface = levels.a > 0.0 ? chaos_coloredSurface(texel.rgb, levels, chaos_coloredSurfaceTint) : texel.rgb;
    vec3 shaded = mix(surface * chaosLightmap(levels) * diffuse, texel.rgb, clamp(effectFragment.emissive, 0.0, 1.0));

    float fogFactor = clamp((vFogDistance - FogStart) / max(FogEnd - FogStart, 1.0e-4), 0.0, 1.0);
    fragColor = vec4(mix(shaded, FogColor.rgb, fogFactor * FogColor.a), texel.a);
}

#version 430 core

#include "effect_api.glsl"
// @chaos_effect_hook

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
// Effect mask texture; ChaosEffectHasMask is 0 when the effect has none.
uniform sampler2D ChaosEffectMask;
uniform int ChaosEffectHasMask;

uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float AlphaCutoff;
uniform float EngineTime;
uniform vec3 Light0Direction;
uniform vec3 Light1Direction;

in vec2 vTexCoord;
flat in vec4 vEffectParams;
flat in int vBone;
in vec4 vColor;
flat in ivec2 vLightCoord;
in float vFogDistance;
in vec3 vNormal;
flat in int vFaceVisible;
flat in vec4 vOverlay;

out vec4 fragColor;

void main() {
    if (vFaceVisible == 0) {
        discard;
    }

    vec4 texel = texture(Sampler0, vTexCoord) * vColor;
    // Hurt/death overlay, mixed before lighting like vanilla's entity shaders.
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
    float diffuse = min(1.0, 0.4 + 0.6 * (light0 + light1));

    vec4 lightmap = texelFetch(Sampler2, vLightCoord, 0);
    vec3 shaded = mix(texel.rgb * lightmap.rgb * diffuse, texel.rgb, clamp(effectFragment.emissive, 0.0, 1.0));

    float fogFactor = clamp((vFogDistance - FogStart) / max(FogEnd - FogStart, 1.0e-4), 0.0, 1.0);
    fragColor = vec4(mix(shaded, FogColor.rgb, fogFactor * FogColor.a), texel.a);
}

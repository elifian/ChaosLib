#version 430 core

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform samplerBuffer EmissiveBoneMaskSampler;

uniform vec3 Light1Direction;
uniform vec3 SunDirection;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform int UseEmissiveLayer;
uniform int BoneCount;

in vec2 texCoord0;
in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec3 worldPositionValue;
in vec3 worldBlockLightDirValue;
in float blockLightStrengthValue;
in vec4 tintColorValue;
flat in float emissiveStrengthValue;
flat in int boneIndexValue;
flat in int emissiveBoneTexelIndex;

out vec4 fragColor;

const float ALPHA_CUTOFF = 0.1;
const float LIGHT_POWER = 0.6;
const float AMBIENT_LIGHT = 0.4;
const float AMBIENT_SHADOW_FLOOR = 0.38;
const float BLOCK_LIGHT_AMBIENT_SHARE = 0.35;

float diffuseLight(vec3 normal) {
    vec2 light = max(vec2(0.0), vec2(dot(SunDirection, normal), dot(Light1Direction, normal)));
    return min(1.0, (light.x + light.y) * LIGHT_POWER + AMBIENT_LIGHT);
}

vec4 linearFog(vec4 color) {
    float fogValue = clamp((vertexDistance - FogStart) / max(FogEnd - FogStart, 1.0e-4), 0.0, 1.0);
    return vec4(mix(color.rgb, FogColor.rgb, fogValue * FogColor.a), color.a);
}

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < ALPHA_CUTOFF) {
        discard;
    }

    vec3 emissiveColor = vec3(0.0);
    float emissiveFactor = 0.0;
    if (UseEmissiveLayer != 0 && boneIndexValue >= 0 && boneIndexValue < BoneCount && emissiveBoneTexelIndex >= 0
            && texelFetch(EmissiveBoneMaskSampler, emissiveBoneTexelIndex).r > 0.5) {
        vec4 emissiveSample = texture(Sampler1, texCoord0);
        emissiveColor = emissiveSample.rgb * ColorModulator.rgb * tintColorValue.rgb;
        emissiveFactor = emissiveSample.a * emissiveStrengthValue * tintColorValue.a;
    }

    color *= vertexColor * ColorModulator * tintColorValue;
    color *= lightMapColor;
    vec3 faceNormal = normalize(cross(dFdx(worldPositionValue), dFdy(worldPositionValue)));
    float directionalLight = diffuseLight(faceNormal);
    float blockLightStrength = clamp(blockLightStrengthValue, 0.0, 1.0);
    float blockLightFacing = BLOCK_LIGHT_AMBIENT_SHARE;
    if (dot(worldBlockLightDirValue, worldBlockLightDirValue) > 0.0) {
        blockLightFacing = mix(BLOCK_LIGHT_AMBIENT_SHARE, 1.0, max(dot(faceNormal, normalize(worldBlockLightDirValue)), 0.0));
    }
    float shadowFloor = mix(AMBIENT_SHADOW_FLOOR, 1.0, blockLightStrength * blockLightFacing);
    color.rgb *= max(directionalLight, shadowFloor);
    if (emissiveFactor > 0.0) {
        color.rgb = mix(color.rgb, emissiveColor, clamp(emissiveFactor, 0.0, 1.0));
    }
    fragColor = linearFog(color);
}

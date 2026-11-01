#version 150

#moj_import <fog.glsl>
#moj_import <light.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
uniform vec3 SunDirection;
uniform mat3 IViewRotMat;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform int UseEmissiveLayer;
uniform float EmissiveStrength;
uniform samplerBuffer EmissiveBoneMaskSampler;
uniform int BoneCount;

in vec2 texCoord0;
in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec3 viewPositionValue;
in vec3 worldPositionValue;
flat in vec3 flatFaceNormalValue;
in vec3 worldLight0Value;
in vec3 worldLight1Value;
in vec3 worldBlockLightDirValue;
in float blockLightStrengthValue;
in vec4 tintColorValue;
flat in float emissiveStrengthValue;
flat in int boneIndexValue;
flat in int emissiveBoneTexelIndex;

out vec4 fragColor;

const float AMBIENT_SHADOW_FLOOR = 0.38;
const float BLOCK_LIGHT_AMBIENT_SHARE = 0.35;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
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
    vec3 faceNormal = normalize(flatFaceNormalValue);
    if (dot(faceNormal, viewPositionValue) > 0.0) faceNormal = -faceNormal;
    vec3 sunViewDirection = transpose(IViewRotMat) * SunDirection;
    vec3 directionalLight = minecraft_mix_light(sunViewDirection, Light1_Direction, faceNormal, vec4(1.0)).rgb;
    float blockLightStrength = clamp(blockLightStrengthValue, 0.0, 1.0);
    float blockLightFacing = BLOCK_LIGHT_AMBIENT_SHARE;
    if (dot(worldBlockLightDirValue, worldBlockLightDirValue) > 0.0) {
        vec3 blockLightViewDirection = transpose(IViewRotMat) * normalize(worldBlockLightDirValue);
        blockLightFacing = mix(BLOCK_LIGHT_AMBIENT_SHARE, 1.0, max(dot(faceNormal, blockLightViewDirection), 0.0));
    }
    float shadowFloor = mix(AMBIENT_SHADOW_FLOOR, 1.0, blockLightStrength * blockLightFacing);
    color.rgb *= max(directionalLight, vec3(shadowFloor));
    if (emissiveFactor > 0.0) {
        color.rgb = mix(color.rgb, emissiveColor, clamp(emissiveFactor, 0.0, 1.0));
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}

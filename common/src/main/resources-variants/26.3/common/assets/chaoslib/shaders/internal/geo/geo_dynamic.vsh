#version 430 core

#include "/assets/minecraft/shaders/include/chaos_bone_transform.glsl"
#include "light_volume.glsl"

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in int BoneIndex;
layout(location = 4) in vec3 Normal;

uniform samplerBuffer BonePoseSampler;
uniform isamplerBuffer BoneLightSampler;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 IViewRotMat;
uniform mat4 TextureMat;
uniform ivec2 LightUV;
uniform int UseBoneLightSampler;
uniform int BoneCount;
uniform int BoneDataResolved;
uniform int BonePoseBase;
uniform float EmissiveStrength;
uniform vec3 CameraWorldPos;

out vec2 texCoord0;
out float vertexDistance;
out vec4 vertexColor;
out vec4 lightMapColor;
out vec3 worldPositionValue;
out vec3 worldBlockLightDirValue;
out float blockLightStrengthValue;
out vec4 tintColorValue;
flat out float emissiveStrengthValue;
flat out int boneIndexValue;
flat out int emissiveBoneTexelIndex;

vec4 readBonePoseTexel(int texelIndex) {
    return texelFetch(BonePoseSampler, BonePoseBase + texelIndex);
}

mat4 readBonePoseData(int boneIndex) {
    int base = boneIndex * 4;
    return mat4(
        readBonePoseTexel(base),
        readBonePoseTexel(base + 1),
        readBonePoseTexel(base + 2),
        readBonePoseTexel(base + 3)
    );
}

mat4 buildLocalMatrix(int boneIndex) {
    return chaos_boneLocalMatrix(readBonePoseData(boneIndex));
}

mat4 resolveBoneMatrix(int boneIndex) {
    if (BoneDataResolved != 0) {
        return readBonePoseData(boneIndex);
    }

    mat4 finalMatrix = mat4(1.0);
    int current = boneIndex;
    for (int i = 0; i < BoneCount; i++) {
        if (current < 0) {
            break;
        }

        mat4 pose = readBonePoseData(current);
        finalMatrix = buildLocalMatrix(current) * finalMatrix;
        current = int(round(pose[0].w));
    }
    return finalMatrix;
}

int resolvePackedLight(int boneIndex) {
    if (UseBoneLightSampler != 0) {
        return texelFetch(BoneLightSampler, boneIndex).r;
    }

    return (LightUV.x & 0xFFFF) | ((LightUV.y & 0xFFFF) << 16);
}

void main() {
    mat3 viewRotation = mat3(IViewRotMat);
    mat4 boneMat = resolveBoneMatrix(BoneIndex);
    vec4 modelPosition = boneMat * vec4(Position, 1.0);
    vec4 viewPosition = ModelViewMat * modelPosition;
    vec3 worldPos = CameraWorldPos + viewRotation * viewPosition.xyz;
    vec3 modelNormal = normalize(mat3(boneMat) * Normal);
    vec3 viewNormal = normalize(mat3(ModelViewMat) * modelNormal);
    vec3 worldNormal = normalize(viewRotation * viewNormal);
    int fallbackPackedLight = resolvePackedLight(BoneIndex);
    int packedLight = sampleWorldLight(worldPos, worldNormal, fallbackPackedLight);
    ivec2 lightUv = ivec2(packedLight & 0xFFFF, (packedLight >> 16) & 0xFFFF);
    vec4 blockLightShading = sampleBlockLightShading(worldPos, worldNormal, packedLight);

    gl_Position = ProjMat * viewPosition;
    worldPositionValue = worldPos;
    worldBlockLightDirValue = blockLightShading.xyz;
    blockLightStrengthValue = blockLightShading.w;
    texCoord0 = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
    vertexDistance = length(viewPosition.xyz);
    lightMapColor = texture(Sampler2, clamp(vec2(lightUv) / 256.0 + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
    vertexColor = Color;
    tintColorValue = vec4(1.0);
    emissiveStrengthValue = EmissiveStrength;
    boneIndexValue = BoneIndex;
    emissiveBoneTexelIndex = BoneIndex;
}

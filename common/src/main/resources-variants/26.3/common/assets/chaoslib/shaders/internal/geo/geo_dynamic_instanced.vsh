#version 430 core

#include "/assets/minecraft/shaders/include/chaos_bone_transform.glsl"
#include "light_volume.glsl"

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in int BoneIndex;
layout(location = 4) in vec3 Normal;

uniform samplerBuffer BonePoseSampler;
uniform samplerBuffer InstanceMatrixSampler;
uniform isamplerBuffer InstancePackedLightSampler;
uniform samplerBuffer InstanceEmissiveStrengthSampler;
uniform samplerBuffer InstanceColorSampler;
uniform isamplerBuffer InstancePoseBaseSampler;
uniform isamplerBuffer InstanceEmissiveBaseSampler;
uniform isamplerBuffer InstanceLightBaseSampler;
uniform isamplerBuffer BoneLightSampler;
uniform sampler2D Sampler2;
uniform mat4 ProjMat;
uniform mat4 IViewRotMat;
uniform mat4 TextureMat;
uniform int UseBoneLightSampler;
uniform int UseEmissiveLayer;
uniform int BoneCount;
uniform int BoneDataResolved;
uniform int ChaosInstanceBase;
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

vec4 readBonePoseTexel(int texelIndex, int poseBase) {
    return texelFetch(BonePoseSampler, poseBase + texelIndex);
}

int readPackedLight(int instanceIndex) {
    return texelFetch(InstancePackedLightSampler, instanceIndex).r;
}

float readEmissiveStrength(int instanceIndex) {
    return texelFetch(InstanceEmissiveStrengthSampler, instanceIndex).r;
}

vec4 readInstanceColor(int instanceIndex) {
    return texelFetch(InstanceColorSampler, instanceIndex);
}

int readPoseBase(int instanceIndex) {
    return texelFetch(InstancePoseBaseSampler, instanceIndex).r;
}

int readEmissiveBase(int instanceIndex) {
    return texelFetch(InstanceEmissiveBaseSampler, instanceIndex).r;
}

int readLightBase(int instanceIndex) {
    return texelFetch(InstanceLightBaseSampler, instanceIndex).r;
}

mat4 readBonePoseData(int boneIndex, int poseBase) {
    int base = boneIndex * CHAOS_MAT4_TEXELS;
    return mat4(
        readBonePoseTexel(base, poseBase),
        readBonePoseTexel(base + 1, poseBase),
        readBonePoseTexel(base + 2, poseBase),
        readBonePoseTexel(base + 3, poseBase)
    );
}

mat4 readInstanceMatrix(int instanceIndex) {
    int base = instanceIndex * CHAOS_MAT4_TEXELS;
    return mat4(
        texelFetch(InstanceMatrixSampler, base),
        texelFetch(InstanceMatrixSampler, base + 1),
        texelFetch(InstanceMatrixSampler, base + 2),
        texelFetch(InstanceMatrixSampler, base + 3)
    );
}

mat4 buildLocalMatrix(int boneIndex, int poseBase) {
    return chaos_boneLocalMatrix(readBonePoseData(boneIndex, poseBase));
}

mat4 resolveBoneMatrix(int boneIndex, int poseBase) {
    if (BoneDataResolved != 0) {
        return readBonePoseData(boneIndex, poseBase);
    }

    mat4 finalMatrix = mat4(1.0);
    int current = boneIndex;
    for (int i = 0; i < BoneCount; i++) {
        if (current < 0) {
            break;
        }

        mat4 pose = readBonePoseData(current, poseBase);
        finalMatrix = buildLocalMatrix(current, poseBase) * finalMatrix;
        current = int(round(pose[0].w));
    }
    return finalMatrix;
}

int resolvePackedLight(int instanceIndex, int boneIndex) {
    if (UseBoneLightSampler != 0) {
        return texelFetch(BoneLightSampler, readLightBase(instanceIndex) + boneIndex).r;
    }

    return readPackedLight(instanceIndex);
}

void main() {
    mat3 viewRotation = mat3(IViewRotMat);
    int instanceIndex = ChaosInstanceBase + gl_InstanceID;
    int poseBase = readPoseBase(instanceIndex);
    mat4 boneMat = resolveBoneMatrix(BoneIndex, poseBase);
    mat4 modelViewMat = readInstanceMatrix(instanceIndex);
    vec4 modelPosition = boneMat * vec4(Position, 1.0);
    vec4 viewPosition = modelViewMat * modelPosition;
    vec3 worldPos = CameraWorldPos + viewRotation * viewPosition.xyz;
    vec3 modelNormal = normalize(mat3(boneMat) * Normal);
    vec3 viewNormal = normalize(mat3(modelViewMat) * modelNormal);
    vec3 worldNormal = normalize(viewRotation * viewNormal);
    int fallbackPackedLight = resolvePackedLight(instanceIndex, BoneIndex);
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
    tintColorValue = readInstanceColor(instanceIndex);
    emissiveStrengthValue = UseEmissiveLayer != 0 ? readEmissiveStrength(instanceIndex) : 0.0;
    boneIndexValue = BoneIndex;
    emissiveBoneTexelIndex = UseEmissiveLayer != 0 ? readEmissiveBase(instanceIndex) + BoneIndex : -1;
}

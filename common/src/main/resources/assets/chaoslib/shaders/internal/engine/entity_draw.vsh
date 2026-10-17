#version 430 core

#include "shared.glsl"
#include "effect_api.glsl"
// @chaos_effect_hook

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in int BoneIndex;
layout(location = 4) in vec4 Normal;
layout(location = 5) in vec2 MidTexCoord;
layout(location = 6) in vec4 Tangent;
layout(location = 7) in uint InstanceId;

layout(std430, binding = CHAOS_BINDING_ENGINE_INSTANCES) readonly buffer ChaosEngineEntityInstances {
    ChaosEngineEntityInstance instances[];
};

layout(std430, binding = CHAOS_BINDING_ENGINE_POSES) readonly buffer ChaosEnginePoseBank {
    mat4 poses[];
};

uniform mat4 ProjMat;
uniform mat4 ModelViewMat;
uniform ivec3 CameraBlock;
uniform vec3 CameraFrac;
uniform float EngineTime;
uniform float PartialTick;

out vec2 vTexCoord;
flat out vec4 vEffectParams;
flat out int vBone;
out vec4 vColor;
flat out ivec2 vLightCoord;
out float vFogDistance;
out vec3 vNormal;
flat out vec4 vOverlay;
out vec3 vRelative;

void main() {
    ChaosEngineEntityInstance instance = instances[InstanceId];

    float phase = uintBitsToFloat(instance.misc.y);
    float speed = uintBitsToFloat(instance.misc.z);
    uint bucketCount = max(instance.pose.y, 1u);
    float cycle = fract(EngineTime * speed + phase);
    uint bucket = uint(cycle * float(bucketCount) + 0.5) % bucketCount;
    uint matrixIndex = instance.pose.x + bucket * instance.pose.z + uint(max(BoneIndex, 0));

    mat4 boneMatrix = poses[matrixIndex];
    vec3 local = (boneMatrix * vec4(Position, 1.0)).xyz;
    vec3 localNormal = mat3(boneMatrix) * Normal.xyz;

    ChaosEffectVertex effectVertex = ChaosEffectVertex(local, localNormal, UV0, Color, BoneIndex);
    chaosEffectVertex(effectVertex, instance.effectParams, EngineTime);
    local = effectVertex.position;
    localNormal = effectVertex.normal;
    vEffectParams = instance.effectParams;
    vBone = BoneIndex;

    float deathRoll = instance.effects.z;
    if (deathRoll != 0.0) {
        float deadTicks = max(EngineTime - instance.effects.y, 0.0) * 20.0;
        float roll = min(sqrt(deadTicks / 20.0 * 1.6), 1.0) * deathRoll;
        float sinRoll = sin(roll);
        float cosRoll = cos(roll);
        local = vec3(cosRoll * local.x - sinRoll * local.y, sinRoll * local.x + cosRoll * local.y, local.z);
        localNormal = vec3(
                cosRoll * localNormal.x - sinRoll * localNormal.y,
                sinRoll * localNormal.x + cosRoll * localNormal.y,
                localNormal.z);
    }

    float partialTick = fract(PartialTick - instance.pitch.z);
    float pitch = mix(instance.pitch.x, instance.pitch.y, partialTick);
    float sinPitch = sin(pitch);
    float cosPitch = cos(pitch);
    local = vec3(local.x, cosPitch * local.y - sinPitch * local.z, sinPitch * local.y + cosPitch * local.z);
    localNormal = vec3(
            localNormal.x,
            cosPitch * localNormal.y - sinPitch * localNormal.z,
            sinPitch * localNormal.y + cosPitch * localNormal.z);

    float prevYaw = instance.prevOffsetAndYaw.w;
    float currYaw = instance.currOffsetAndYaw.w;
    float yawDelta = currYaw - prevYaw;
    yawDelta -= 6.28318530718 * floor((yawDelta + 3.14159265359) / 6.28318530718);
    float yaw = prevYaw + yawDelta * partialTick;
    float sinYaw = sin(yaw);
    float cosYaw = cos(yaw);
    local = vec3(cosYaw * local.x + sinYaw * local.z, local.y, -sinYaw * local.x + cosYaw * local.z);
    localNormal = vec3(
            cosYaw * localNormal.x + sinYaw * localNormal.z,
            localNormal.y,
            -sinYaw * localNormal.x + cosYaw * localNormal.z);

    vec3 prevCentre = chaosEngineEntityCentre(
            instance.prevBlockAndSlot.xyz, instance.prevOffsetAndYaw.xyz, CameraBlock, CameraFrac);
    vec3 currCentre = chaosEngineEntityCentre(
            instance.currBlockAndFlags.xyz, instance.currOffsetAndYaw.xyz, CameraBlock, CameraFrac);
    vec3 relative = mix(prevCentre, currCentre, partialTick) + local;
    vec4 viewPosition = ModelViewMat * vec4(relative, 1.0);

    gl_Position = ProjMat * viewPosition;
    vRelative = relative;
    vFogDistance = length(viewPosition.xyz);
    vTexCoord = effectVertex.uv;
    vNormal = normalize(localNormal);

    vec4 tint = vec4(
        float((instance.pose.w >> 24) & 0xFFu),
        float((instance.pose.w >> 16) & 0xFFu),
        float((instance.pose.w >> 8) & 0xFFu),
        float(instance.pose.w & 0xFFu)) / 255.0;
    tint.a *= 1.0 - instance.effects.w;
    vColor = effectVertex.color * tint;

    uint overlay = floatBitsToUint(instance.effects.x);
    vOverlay = vec4(
        float((overlay >> 16) & 0xFFu),
        float((overlay >> 8) & 0xFFu),
        float(overlay & 0xFFu),
        float((overlay >> 24) & 0xFFu)) / 255.0;

    uint packedLight = instance.misc.x;
    vLightCoord = ivec2(int((packedLight >> 4) & 0xFu), int((packedLight >> 20) & 0xFu));
}

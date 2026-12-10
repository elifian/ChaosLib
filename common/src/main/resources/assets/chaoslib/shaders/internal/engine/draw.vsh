#version 430 core

#include "shared.glsl"
#include "spaces.glsl"
#include "effect_api.glsl"
#include "channels.glsl"
// @chaos_effect_hook

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in int BoneIndex;
layout(location = 4) in vec4 Normal;
layout(location = 5) in vec2 MidTexCoord;
layout(location = 6) in vec4 Tangent;
layout(location = 7) in uint InstanceId;

layout(std430, binding = CHAOS_BINDING_ENGINE_INSTANCES) readonly buffer ChaosEngineInstances {
    ChaosEngineInstance instances[];
};

uniform mat4 ProjMat;
uniform mat4 ModelViewMat;
uniform ivec3 CameraBlock;
uniform vec3 CameraFrac;
uniform float EngineTime;
uniform mat4 ChaosRoot;

out vec2 vTexCoord;
flat out vec4 vEffectParams;
flat out int vBone;
out vec4 vColor;
flat out ivec2 vLightCoord;
out float vFogDistance;
out vec3 vNormal;
flat out vec4 vOverlay;
out vec3 vRelative;

mat4 chaosBonePose(ChaosEngineInstance instance, uint bucketCount) {
    uint boneOffset = instance.pose.x + uint(max(BoneIndex, 0));
    if (bucketCount == 1u) return poses[boneOffset];

    float speed = uintBitsToFloat(instance.misc.w);
    float cycle;
    if ((instance.misc.z & CHAOS_ENGINE_FLAG_ANIM_TRIGGERED) != 0u) {
        float triggerTime = uintBitsToFloat(instance.pose.w);
        float startCycle = uintBitsToFloat(instance.faceLight.z);
        float targetCycle = float(instance.misc.z >> CHAOS_ENGINE_TARGET_SHIFT) / 65535.0;
        float distance = max(abs(targetCycle - startCycle), 1.0e-4);
        float progress = clamp(max(EngineTime - triggerTime, 0.0) * speed / distance, 0.0, 1.0);
        cycle = mix(startCycle, targetCycle, progress);
    } else {
        float phase = uintBitsToFloat(instance.pose.w);
        cycle = fract(EngineTime * speed + phase);
    }
    bool triggered = (instance.misc.z & CHAOS_ENGINE_FLAG_ANIM_TRIGGERED) != 0u;
    float bucketPosition = cycle * float(bucketCount);
    uint bucket = min(uint(bucketPosition), bucketCount - 1u);
    uint nextBucket = triggered
        ? min(bucket + 1u, bucketCount - 1u)
        : (bucket + 1u) % bucketCount;
    float bucketFraction = clamp(bucketPosition - float(bucket), 0.0, 1.0);

    mat4 currentPose = poses[boneOffset + bucket * instance.pose.z];
    mat4 nextPose = poses[boneOffset + nextBucket * instance.pose.z];
    return mat4(
        mix(currentPose[0], nextPose[0], bucketFraction),
        mix(currentPose[1], nextPose[1], bucketFraction),
        mix(currentPose[2], nextPose[2], bucketFraction),
        mix(currentPose[3], nextPose[3], bucketFraction));
}

void main() {
    ChaosEngineInstance instance = instances[InstanceId];
    uint bucketCount = max(instance.pose.y, 1u);
    mat4 boneMatrix = ChaosRoot * chaosBonePose(instance, bucketCount);
    vec3 local = (boneMatrix * vec4(Position, 1.0)).xyz * unpackHalf2x16(instance.faceLight.w).x;
    vec3 localNormal = mat3(boneMatrix) * Normal.xyz;

    chaosEffectOrigin = chaosEngineInstanceCentre(instance, CameraBlock, CameraFrac);
    ChaosEffectVertex effectVertex = ChaosEffectVertex(local, localNormal, UV0, Color, BoneIndex);
    chaosEffectVertex(effectVertex, instance.effectParams, EngineTime);
    local = effectVertex.position;
    localNormal = effectVertex.normal;
    vEffectParams = instance.effectParams;
    vBone = BoneIndex;

    float angle = float(instance.faceLight.w >> 16) * (6.28318530718 / 65536.0);
    float sinAngle = sin(angle);
    float cosAngle = cos(angle);
    local = vec3(cosAngle * local.x + sinAngle * local.z, local.y, -sinAngle * local.x + cosAngle * local.z);
    localNormal = vec3(
        cosAngle * localNormal.x + sinAngle * localNormal.z,
        localNormal.y,
        -sinAngle * localNormal.x + cosAngle * localNormal.z);

    uint space = chaosEngineSpace(instance);
    vec3 relative = space == 0u
        ? chaosEngineRelativeCentre(instance, CameraBlock, CameraFrac) + local
        : chaosEngineSpacePoint(space, instance.blockPosAndSlot.xyz, instance.offsetAndRadius.xyz + local);
    vec4 viewPosition = ModelViewMat * vec4(relative, 1.0);

    gl_Position = ProjMat * viewPosition;
    vRelative = relative;
    vFogDistance = length(viewPosition.xyz);
    vTexCoord = effectVertex.uv;
    vNormal = normalize(localNormal);

    int faceBit = chaosEngineFaceBit(vNormal);
    bool occluded = bucketCount > 1u
        ? chaosEngineBoundaryFaceOccluded(instance, faceBit, instance.offsetAndRadius.xyz + local, vNormal)
        : chaosEngineFaceOccluded(instance, faceBit);
    if (occluded) {
        gl_Position = vec4(0.0, 0.0, -2.0, 1.0);
    }
    if (space != 0u) {
        vNormal = normalize(chaosEngineSpaceVector(space, vNormal));
    }
    vOverlay = vec4(0.0);

    vec4 tint = vec4(
        float((instance.misc.x >> 24) & 0xFFu),
        float((instance.misc.x >> 16) & 0xFFu),
        float((instance.misc.x >> 8) & 0xFFu),
        float(instance.misc.x & 0xFFu)) / 255.0;
    vColor = effectVertex.color * tint;

    vLightCoord = chaosEngineFaceLightCoord(instance, bucketCount > 1u ? -1 : faceBit);
}

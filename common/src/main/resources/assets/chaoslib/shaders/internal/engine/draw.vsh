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

layout(std430, binding = 0) readonly buffer ChaosEngineInstances {
    ChaosEngineInstance instances[];
};

layout(std430, binding = 4) readonly buffer ChaosEnginePoseBank {
    mat4 poses[];
};

uniform mat4 ProjMat;
uniform mat4 ModelViewMat;
uniform ivec3 CameraBlock;
uniform vec3 CameraFrac;
uniform float EngineTime;

out vec2 vTexCoord;
flat out vec4 vEffectParams;
flat out int vBone;
out vec4 vColor;
flat out ivec2 vLightCoord;
out float vFogDistance;
out vec3 vNormal;
flat out vec4 vOverlay;
flat out int vFaceVisible;

void main() {
    ChaosEngineInstance instance = instances[InstanceId];

    float speed = uintBitsToFloat(instance.misc.w);
    uint bucketCount = max(instance.pose.y, 1u);
    float cycle;
    if ((instance.misc.z & CHAOS_ENGINE_FLAG_ANIM_TRIGGERED) != 0u) {
        float triggerTime = uintBitsToFloat(instance.pose.w);
        float startCycle = uintBitsToFloat(instance.faceLight.z);
        float targetCycle = (instance.misc.z & CHAOS_ENGINE_FLAG_ANIM_TARGET_OPEN) != 0u ? 1.0 : 0.0;
        // Speed is a full end-to-end travel rate, so a transition starting mid-clip has to cover only its
        // remaining distance: otherwise reversing a barely-started animation crawls back over the full time.
        float distance = max(abs(targetCycle - startCycle), 1.0e-4);
        float progress = clamp(max(EngineTime - triggerTime, 0.0) * speed / distance, 0.0, 1.0);
        cycle = mix(startCycle, targetCycle, progress);
    } else {
        float phase = uintBitsToFloat(instance.pose.w);
        cycle = fract(EngineTime * speed + phase);
    }
    // Buckets are sampled at uniform clip times, so an eased clip moves several degrees per bucket early on:
    // blend neighbours instead of snapping, or that shows up as stepping.
    bool triggered = (instance.misc.z & CHAOS_ENGINE_FLAG_ANIM_TRIGGERED) != 0u;
    float bucketPosition = cycle * float(bucketCount);
    uint bucket = min(uint(bucketPosition), bucketCount - 1u);
    uint nextBucket = triggered
        ? min(bucket + 1u, bucketCount - 1u)
        : (bucket + 1u) % bucketCount;
    float bucketFraction = clamp(bucketPosition - float(bucket), 0.0, 1.0);
    uint boneOffset = instance.pose.x + uint(max(BoneIndex, 0));

    mat4 currentPose = poses[boneOffset + bucket * instance.pose.z];
    mat4 nextPose = poses[boneOffset + nextBucket * instance.pose.z];
    // mix() has no matrix overload.
    mat4 boneMatrix = mat4(
        mix(currentPose[0], nextPose[0], bucketFraction),
        mix(currentPose[1], nextPose[1], bucketFraction),
        mix(currentPose[2], nextPose[2], bucketFraction),
        mix(currentPose[3], nextPose[3], bucketFraction));
    vec3 local = (boneMatrix * vec4(Position, 1.0)).xyz;
    vec3 localNormal = mat3(boneMatrix) * Normal.xyz;

    ChaosEffectVertex effectVertex = ChaosEffectVertex(local, localNormal, UV0, Color, BoneIndex);
    chaosEffectVertex(effectVertex, instance.effectParams, EngineTime);
    local = effectVertex.position;
    localNormal = effectVertex.normal;
    vEffectParams = instance.effectParams;
    vBone = BoneIndex;

    uint yawSteps = (instance.misc.z >> 1) & 3u;
    float angle = float(yawSteps) * 1.57079632679;
    float sinAngle = sin(angle);
    float cosAngle = cos(angle);
    local = vec3(cosAngle * local.x + sinAngle * local.z, local.y, -sinAngle * local.x + cosAngle * local.z);
    localNormal = vec3(
        cosAngle * localNormal.x + sinAngle * localNormal.z,
        localNormal.y,
        -sinAngle * localNormal.x + cosAngle * localNormal.z);

    vec3 relative = chaosEngineRelativeCentre(instance, CameraBlock, CameraFrac) + local;
    vec4 viewPosition = ModelViewMat * vec4(relative, 1.0);

    gl_Position = ProjMat * viewPosition;
    vFogDistance = length(viewPosition.xyz);
    vTexCoord = effectVertex.uv;
    vNormal = normalize(localNormal);

    // Per-face neighbour light and the occlusion mask describe the block's static axis-aligned cube. An
    // animated bone carries its faces across face buckets mid-rotation, which pops the light and can cull
    // seam faces outright, so animated instances fall back to the flat per-instance light.
    int faceBit = bucketCount > 1u ? -1 : chaosEngineFaceBit(vNormal);
    vFaceVisible = chaosEngineFaceOccluded(instance, faceBit) ? 0 : 1;
    vOverlay = vec4(0.0);

    vec4 tint = vec4(
        float((instance.misc.x >> 24) & 0xFFu),
        float((instance.misc.x >> 16) & 0xFFu),
        float((instance.misc.x >> 8) & 0xFFu),
        float(instance.misc.x & 0xFFu)) / 255.0;
    vColor = effectVertex.color * tint;

    vLightCoord = chaosEngineFaceLightCoord(instance, faceBit);
}

#extension GL_ARB_shader_draw_parameters : enable

uniform isamplerBuffer chaos_EngineVertexData;
uniform isamplerBuffer chaos_EngineInstancesI;
uniform samplerBuffer chaos_EngineInstancesF;
uniform samplerBuffer chaos_EnginePoses;
uniform isamplerBuffer chaos_EngineVisible;
#ifndef GL_ARB_shader_draw_parameters
uniform int chaos_EngineInstanceBase;
#endif
uniform int chaos_EngineVertexStrideInts;
uniform int chaos_EngineBoneOffsetInts;
uniform ivec3 chaos_EngineCameraBlock;
uniform vec3 chaos_EngineCameraFrac;
uniform float chaos_EngineTime;

int chaos_engineInstanceId() {
#ifdef GL_ARB_shader_draw_parameters
    return texelFetch(chaos_EngineVisible, gl_BaseInstanceARB + gl_InstanceID).r;
#else
    return texelFetch(chaos_EngineVisible, chaos_EngineInstanceBase + gl_InstanceID).r;
#endif
}

int chaos_engineBoneIndex() {
    int texel = gl_VertexID * chaos_EngineVertexStrideInts + chaos_EngineBoneOffsetInts;
    return max(texelFetch(chaos_EngineVertexData, texel).r, 0);
}

mat4 chaos_engineBoneMatrix(int instanceId) {
    ivec4 pose = texelFetch(chaos_EngineInstancesI, instanceId * 6 + 2);
    ivec4 misc = texelFetch(chaos_EngineInstancesI, instanceId * 6 + 3);
    float phaseOrTriggerTime = texelFetch(chaos_EngineInstancesF, instanceId * 6 + 2).w;
    float speed = texelFetch(chaos_EngineInstancesF, instanceId * 6 + 3).w;

    int bucketCount = max(pose.y, 1);
    float cycle;
    if ((misc.z & (1 << 9)) != 0) {
        float startCycle = texelFetch(chaos_EngineInstancesF, instanceId * 6 + 4).z;
        float targetCycle = float((misc.z >> 16) & 0xFFFF) / 65535.0;
        float distance = max(abs(targetCycle - startCycle), 1.0e-4);
        float progress =
            clamp(max(chaos_EngineTime - phaseOrTriggerTime, 0.0) * speed / distance, 0.0, 1.0);
        cycle = mix(startCycle, targetCycle, progress);
    } else {
        cycle = fract(chaos_EngineTime * speed + phaseOrTriggerTime);
    }
    bool triggered = (misc.z & (1 << 9)) != 0;
    float bucketPosition = cycle * float(bucketCount);
    int bucket = min(int(bucketPosition), bucketCount - 1);
    int nextBucket = triggered
        ? min(bucket + 1, bucketCount - 1)
        : (bucket + 1) % bucketCount;
    float bucketFraction = clamp(bucketPosition - float(bucket), 0.0, 1.0);
    int boneOffset = pose.x + chaos_engineBoneIndex();

    int base = (boneOffset + bucket * pose.z) * 4;
    int nextBase = (boneOffset + nextBucket * pose.z) * 4;
    return mat4(
        mix(texelFetch(chaos_EnginePoses, base), texelFetch(chaos_EnginePoses, nextBase), bucketFraction),
        mix(texelFetch(chaos_EnginePoses, base + 1), texelFetch(chaos_EnginePoses, nextBase + 1), bucketFraction),
        mix(texelFetch(chaos_EnginePoses, base + 2), texelFetch(chaos_EnginePoses, nextBase + 2), bucketFraction),
        mix(texelFetch(chaos_EnginePoses, base + 3), texelFetch(chaos_EnginePoses, nextBase + 3), bucketFraction)
    );
}

float chaos_engineHalf(int bits) {
    int exponent = (bits >> 10) & 31;
    float mantissa = float(bits & 1023);
    float value = exponent == 0
        ? mantissa * exp2(-24.0)
        : (1.0 + mantissa / 1024.0) * exp2(float(exponent - 15));
    return (bits & 0x8000) != 0 ? -value : value;
}

float chaos_engineYawAngle(int instanceId) {
    int yawScale = texelFetch(chaos_EngineInstancesI, instanceId * 6 + 4).w;
    return float((yawScale >> 16) & 0xFFFF) * (6.28318530718 / 65536.0);
}

float chaos_engineScale(int instanceId) {
    return chaos_engineHalf(texelFetch(chaos_EngineInstancesI, instanceId * 6 + 4).w & 0xFFFF);
}

vec3 chaos_engineApplyYaw(vec3 value, float angle) {
    float sinAngle = sin(angle);
    float cosAngle = cos(angle);
    return vec3(
        cosAngle * value.x + sinAngle * value.z,
        value.y,
        -sinAngle * value.x + cosAngle * value.z);
}

vec3 chaos_engineRelativeCentre(int instanceId) {
    ivec4 blockPosAndSlot = texelFetch(chaos_EngineInstancesI, instanceId * 6);
    vec4 offsetAndRadius = texelFetch(chaos_EngineInstancesF, instanceId * 6 + 1);
    return vec3(blockPosAndSlot.xyz - chaos_EngineCameraBlock)
        + offsetAndRadius.xyz
        - chaos_EngineCameraFrac;
}

int chaos_engineCachedInstance = -1;
mat4 chaos_engineCachedBone = mat4(1.0);
float chaos_engineCachedYaw = 0.0;
float chaos_engineCachedScale = 1.0;

void chaos_engineResolve() {
    if (chaos_engineCachedInstance >= 0) {
        return;
    }

    chaos_engineCachedInstance = chaos_engineInstanceId();
    chaos_engineCachedBone = chaos_engineBoneMatrix(chaos_engineCachedInstance);
    chaos_engineCachedYaw = chaos_engineYawAngle(chaos_engineCachedInstance);
    chaos_engineCachedScale = chaos_engineScale(chaos_engineCachedInstance);
}

vec4 chaos_skinPosition(vec4 position) {
    chaos_engineResolve();
    vec3 local = chaos_engineApplyYaw((chaos_engineCachedBone * position).xyz * chaos_engineCachedScale, chaos_engineCachedYaw);
    return vec4(chaos_engineRelativeCentre(chaos_engineCachedInstance) + local, 1.0);
}

vec3 chaos_skinNormal(vec3 normal) {
    chaos_engineResolve();
    return normalize(chaos_engineApplyYaw(mat3(chaos_engineCachedBone) * normal, chaos_engineCachedYaw));
}

vec4 chaos_skinTangent(vec4 tangent) {
    chaos_engineResolve();
    vec3 skinned = chaos_engineApplyYaw(mat3(chaos_engineCachedBone) * tangent.xyz, chaos_engineCachedYaw);
    return vec4(normalize(skinned), tangent.w);
}

vec4 chaos_lightmapCoord(vec4 skinnedPosition, vec3 skinnedNormal) {
    chaos_engineResolve();
    int packedLight = texelFetch(chaos_EngineInstancesI, chaos_engineCachedInstance * 6 + 3).y;
    return vec4(float(packedLight & 0xFFFF), float((packedLight >> 16) & 0xFFFF), 0.0, 1.0);
}

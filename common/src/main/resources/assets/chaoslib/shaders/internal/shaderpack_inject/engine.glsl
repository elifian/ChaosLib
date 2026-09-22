
// Retained ChaosEngine feed for shader pack vertex stages.
//
// Same four entry points as shaderpack_inject/skinning.glsl, but every input comes from the persistent
// engine buffers instead of per-draw CPU uploads: the instance table, the pose bank and the visible-index
// list produced by the culling pass. Nothing here scales with the number of rendered objects.
//
// Texture buffer views must mirror ChaosEngineBlockTable.RECORD_BYTES and the pose bank layout exactly.
// The block record is five RGBA texels (80 bytes); the fifth (index 4) holds the per-face light bytes
// added for voxel edge lighting. This fast path does not evaluate per-face occlusion culling, so a shader
// pack still draws every face of an admitted retained block - only the native draw path culls hidden faces.

uniform isamplerBuffer chaos_EngineVertexData;   // R32I view over the shared arena vertex buffer
uniform isamplerBuffer chaos_EngineInstancesI;   // RGBA32I, five texels per instance record
uniform samplerBuffer chaos_EngineInstancesF;    // RGBA32F, same buffer, float view
uniform samplerBuffer chaos_EnginePoses;         // RGBA32F, four texels per bone matrix
uniform isamplerBuffer chaos_EngineVisible;      // R32I,    instance ids kept by the culling pass
uniform int chaos_EngineInstanceBase;
uniform int chaos_EngineVertexStrideInts;
uniform int chaos_EngineBoneOffsetInts;
uniform ivec3 chaos_EngineCameraBlock;
uniform vec3 chaos_EngineCameraFrac;
uniform float chaos_EngineTime;

int chaos_engineInstanceId() {
    return texelFetch(chaos_EngineVisible, chaos_EngineInstanceBase + gl_InstanceID).r;
}

int chaos_engineBoneIndex() {
    int texel = gl_VertexID * chaos_EngineVertexStrideInts + chaos_EngineBoneOffsetInts;
    return max(texelFetch(chaos_EngineVertexData, texel).r, 0);
}

// Mirrors ChaosEngineBlockScene's pose bucket addressing. Triggered instances use pose.w as their trigger
// time and the fifth texel's z component as their start cycle; looping instances keep pose.w as phase.
mat4 chaos_engineBoneMatrix(int instanceId) {
    ivec4 pose = texelFetch(chaos_EngineInstancesI, instanceId * 5 + 2);
    ivec4 misc = texelFetch(chaos_EngineInstancesI, instanceId * 5 + 3);
    float phaseOrTriggerTime = texelFetch(chaos_EngineInstancesF, instanceId * 5 + 2).w;
    float speed = texelFetch(chaos_EngineInstancesF, instanceId * 5 + 3).w;

    int bucketCount = max(pose.y, 1);
    float cycle;
    if ((misc.z & (1 << 9)) != 0) {
        float startCycle = texelFetch(chaos_EngineInstancesF, instanceId * 5 + 4).z;
        float targetCycle = (misc.z & (1 << 10)) != 0 ? 1.0 : 0.0;
        float distance = max(abs(targetCycle - startCycle), 1.0e-4);
        float progress =
            clamp(max(chaos_EngineTime - phaseOrTriggerTime, 0.0) * speed / distance, 0.0, 1.0);
        cycle = mix(startCycle, targetCycle, progress);
    } else {
        cycle = fract(chaos_EngineTime * speed + phaseOrTriggerTime);
    }
    // Same neighbour blend as draw.vsh.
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

float chaos_engineYawAngle(int instanceId) {
    int flags = texelFetch(chaos_EngineInstancesI, instanceId * 5 + 3).z;
    return float((flags >> 1) & 3) * 1.57079632679;
}

vec3 chaos_engineApplyYaw(vec3 value, float angle) {
    float sinAngle = sin(angle);
    float cosAngle = cos(angle);
    return vec3(
        cosAngle * value.x + sinAngle * value.z,
        value.y,
        -sinAngle * value.x + cosAngle * value.z);
}

// Camera-relative block centre of an instance, matching shared.glsl chaosEngineRelativeCentre.
vec3 chaos_engineRelativeCentre(int instanceId) {
    ivec4 blockPosAndSlot = texelFetch(chaos_EngineInstancesI, instanceId * 5);
    vec4 offsetAndRadius = texelFetch(chaos_EngineInstancesF, instanceId * 5 + 1);
    return vec3(blockPosAndSlot.xyz - chaos_EngineCameraBlock)
        + offsetAndRadius.xyz
        - chaos_EngineCameraFrac;
}

int chaos_engineCachedInstance = -1;
mat4 chaos_engineCachedBone = mat4(1.0);
float chaos_engineCachedYaw = 0.0;

void chaos_engineResolve() {
    if (chaos_engineCachedInstance >= 0) {
        return;
    }

    chaos_engineCachedInstance = chaos_engineInstanceId();
    chaos_engineCachedBone = chaos_engineBoneMatrix(chaos_engineCachedInstance);
    chaos_engineCachedYaw = chaos_engineYawAngle(chaos_engineCachedInstance);
}

/** Returns the camera-relative world position; the pack multiplies it by its own model-view matrix. */
vec4 chaos_skinPosition(vec4 position) {
    chaos_engineResolve();
    vec3 local = chaos_engineApplyYaw((chaos_engineCachedBone * position).xyz, chaos_engineCachedYaw);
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
    int packedLight = texelFetch(chaos_EngineInstancesI, chaos_engineCachedInstance * 5 + 3).y;
    return vec4(float(packedLight & 0xFFFF), float((packedLight >> 16) & 0xFFFF), 0.0, 1.0);
}

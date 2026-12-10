uniform isamplerBuffer chaos_EngineVertexData;
uniform isamplerBuffer chaos_EngineInstancesI;
uniform samplerBuffer chaos_EngineInstancesF;
uniform samplerBuffer chaos_EnginePoses;
uniform isamplerBuffer chaos_EngineVisible;
uniform samplerBuffer chaos_EngineSpaces;
uniform int chaos_EngineInstanceBase;
uniform int chaos_EngineVertexStrideInts;
uniform int chaos_EngineBoneOffsetInts;
uniform ivec3 chaos_EngineCameraBlock;
uniform vec3 chaos_EngineCameraFrac;
uniform float chaos_EngineTime;
uniform int chaos_EngineEntityLayout;
uniform float chaos_EnginePartialTick;
uniform float chaos_EnginePreviousTime;
uniform float chaos_EnginePreviousPartialTick;
uniform mat4 chaos_EngineRoot;

int chaos_engineInstanceId() {
    return texelFetch(chaos_EngineVisible, chaos_EngineInstanceBase + gl_InstanceID).r;
}

int chaos_engineBoneIndex() {
    int texel = gl_VertexID * chaos_EngineVertexStrideInts + chaos_EngineBoneOffsetInts;
    return max(texelFetch(chaos_EngineVertexData, texel).r, 0);
}

mat4 chaos_engineBoneMatrix(int instanceId, float time) {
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
            clamp(max(time - phaseOrTriggerTime, 0.0) * speed / distance, 0.0, 1.0);
        cycle = mix(startCycle, targetCycle, progress);
    } else {
        cycle = fract(time * speed + phaseOrTriggerTime);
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

mat3 chaos_engineYawMatrix(float angle) {
    float sinAngle = sin(angle);
    float cosAngle = cos(angle);
    return mat3(cosAngle, 0.0, -sinAngle, 0.0, 1.0, 0.0, sinAngle, 0.0, cosAngle);
}

mat4 chaos_engineEntityBoneMatrix(int base, float time) {
    ivec4 pose = texelFetch(chaos_EngineInstancesI, base + 4);
    ivec4 misc = texelFetch(chaos_EngineInstancesI, base + 5);
    float cycle = fract(time * intBitsToFloat(misc.z) + intBitsToFloat(misc.y));
    int bucketCount = max(pose.y, 1);
    int bucket = int(cycle * float(bucketCount) + 0.5) % bucketCount;
    int matrix = (pose.x + bucket * pose.z + chaos_engineBoneIndex()) * 4;
    return mat4(
        texelFetch(chaos_EnginePoses, matrix),
        texelFetch(chaos_EnginePoses, matrix + 1),
        texelFetch(chaos_EnginePoses, matrix + 2),
        texelFetch(chaos_EnginePoses, matrix + 3));
}

float chaos_engineEntityPartialTick(int base, float partialTick) {
    return fract(partialTick - texelFetch(chaos_EngineInstancesF, base + 6).z);
}

mat3 chaos_engineEntityRotation(int base, float time, float partialTick) {
    vec4 effects = texelFetch(chaos_EngineInstancesF, base + 7);
    float roll = 0.0;
    if (effects.z != 0.0) {
        float deadTicks = max(time - effects.y, 0.0) * 20.0;
        roll = min(sqrt(deadTicks / 20.0 * 1.6), 1.0) * effects.z;
    }
    float sinRoll = sin(roll);
    float cosRoll = cos(roll);
    mat3 rollMatrix = mat3(cosRoll, sinRoll, 0.0, -sinRoll, cosRoll, 0.0, 0.0, 0.0, 1.0);

    vec2 pitches = texelFetch(chaos_EngineInstancesF, base + 6).xy;
    float pitch = mix(pitches.x, pitches.y, partialTick);
    float sinPitch = sin(pitch);
    float cosPitch = cos(pitch);
    mat3 pitchMatrix = mat3(1.0, 0.0, 0.0, 0.0, cosPitch, sinPitch, 0.0, -sinPitch, cosPitch);

    float previousYaw = texelFetch(chaos_EngineInstancesF, base + 1).w;
    float yawDelta = texelFetch(chaos_EngineInstancesF, base + 3).w - previousYaw;
    yawDelta -= 6.28318530718 * floor((yawDelta + 3.14159265359) / 6.28318530718);
    return chaos_engineYawMatrix(previousYaw + yawDelta * partialTick) * pitchMatrix * rollMatrix;
}

vec3 chaos_engineEntityCentre(int base, float partialTick) {
    vec3 previous = vec3(texelFetch(chaos_EngineInstancesI, base).xyz - chaos_EngineCameraBlock)
        + texelFetch(chaos_EngineInstancesF, base + 1).xyz;
    vec3 current = vec3(texelFetch(chaos_EngineInstancesI, base + 2).xyz - chaos_EngineCameraBlock)
        + texelFetch(chaos_EngineInstancesF, base + 3).xyz;
    return mix(previous, current, partialTick) - chaos_EngineCameraFrac;
}

vec3 chaos_engineBlockCentre(int instanceId) {
    ivec4 blockPosAndSlot = texelFetch(chaos_EngineInstancesI, instanceId * 6);
    vec4 offsetAndRadius = texelFetch(chaos_EngineInstancesF, instanceId * 6 + 1);
    return vec3(blockPosAndSlot.xyz - chaos_EngineCameraBlock)
        + offsetAndRadius.xyz
        - chaos_EngineCameraFrac;
}

int chaos_engineSpace(int instanceId) {
    return (texelFetch(chaos_EngineInstancesI, instanceId * 6 + 4).y >> 16) & 0xFFFF;
}

int chaos_engineCachedInstance = -1;
int chaos_engineCachedRecord = 0;
mat4 chaos_engineCachedBone = mat4(1.0);
mat3 chaos_engineCachedRotation = mat3(1.0);
vec3 chaos_engineCachedCentre = vec3(0.0);
float chaos_engineCachedScale = 1.0;

void chaos_engineResolve() {
    if (chaos_engineCachedInstance >= 0) {
        return;
    }

    int instanceId = chaos_engineInstanceId();
    chaos_engineCachedInstance = instanceId;
    if (chaos_EngineEntityLayout != 0) {
        int base = instanceId * 9;
        chaos_engineCachedRecord = base;
        chaos_engineCachedBone = chaos_engineEntityBoneMatrix(base, chaos_EngineTime);
        float partialTick = chaos_engineEntityPartialTick(base, chaos_EnginePartialTick);
        chaos_engineCachedRotation = chaos_engineEntityRotation(base, chaos_EngineTime, partialTick);
        chaos_engineCachedCentre = chaos_engineEntityCentre(base, partialTick);
    } else {
        chaos_engineCachedRecord = instanceId * 6;
        chaos_engineCachedBone = chaos_EngineRoot * chaos_engineBoneMatrix(instanceId, chaos_EngineTime);
        chaos_engineCachedScale = chaos_engineScale(instanceId);
        chaos_engineCachedRotation = chaos_engineYawMatrix(chaos_engineYawAngle(instanceId)) * chaos_engineCachedScale;
        int space = chaos_engineSpace(instanceId);
        if (space == 0) {
            chaos_engineCachedCentre = chaos_engineBlockCentre(instanceId);
        } else {
            vec4 row0 = texelFetch(chaos_EngineSpaces, space * 4);
            vec4 row1 = texelFetch(chaos_EngineSpaces, space * 4 + 1);
            vec4 row2 = texelFetch(chaos_EngineSpaces, space * 4 + 2);
            ivec3 anchor = floatBitsToInt(texelFetch(chaos_EngineSpaces, space * 4 + 3).xyz);
            vec4 point = vec4(vec3(texelFetch(chaos_EngineInstancesI, instanceId * 6).xyz - anchor)
                + texelFetch(chaos_EngineInstancesF, instanceId * 6 + 1).xyz, 1.0);
            chaos_engineCachedCentre = vec3(dot(row0, point), dot(row1, point), dot(row2, point));
            chaos_engineCachedRotation = transpose(mat3(row0.xyz, row1.xyz, row2.xyz)) * chaos_engineCachedRotation;
        }
    }
}

vec4 chaos_skinPosition(vec4 position) {
    chaos_engineResolve();
    vec3 local = chaos_engineCachedRotation * (chaos_engineCachedBone * position).xyz;
    return vec4(chaos_engineCachedCentre + local, 1.0);
}

// Model space of an effect vertex hook: posed and scaled like the engine's own draw.vsh, before yaw and placement.
vec3 chaos_engineLocalPosition(vec3 position) {
    chaos_engineResolve();
    return (chaos_engineCachedBone * vec4(position, 1.0)).xyz * chaos_engineCachedScale;
}

vec3 chaos_engineLocalNormal(vec3 normal) {
    chaos_engineResolve();
    return mat3(chaos_engineCachedBone) * normal;
}

vec3 chaos_enginePlace(vec3 local) {
    chaos_engineResolve();
    return chaos_engineCachedCentre + chaos_engineCachedRotation * (local / chaos_engineCachedScale);
}

vec3 chaos_enginePlaceNormal(vec3 normal) {
    chaos_engineResolve();
    return normalize(chaos_engineCachedRotation * normal);
}

bool chaos_enginePreviousResolved = false;
mat4 chaos_enginePreviousBone = mat4(1.0);
mat3 chaos_enginePreviousRotation = mat3(1.0);
vec3 chaos_enginePreviousCentre = vec3(0.0);

void chaos_engineResolvePrevious() {
    if (chaos_enginePreviousResolved) {
        return;
    }

    chaos_engineResolve();
    chaos_enginePreviousResolved = true;
    chaos_enginePreviousRotation = chaos_engineCachedRotation;
    chaos_enginePreviousCentre = chaos_engineCachedCentre;
    if (chaos_EngineEntityLayout != 0) {
        int base = chaos_engineCachedRecord;
        chaos_enginePreviousBone = chaos_engineEntityBoneMatrix(base, chaos_EnginePreviousTime);
        float partialTick = chaos_engineEntityPartialTick(base, chaos_EnginePreviousPartialTick);
        chaos_enginePreviousRotation = chaos_engineEntityRotation(base, chaos_EnginePreviousTime, partialTick);
        chaos_enginePreviousCentre = chaos_engineEntityCentre(base, partialTick);
    } else {
        chaos_enginePreviousBone = chaos_EngineRoot * chaos_engineBoneMatrix(chaos_engineCachedInstance, chaos_EnginePreviousTime);
    }
}

vec4 chaos_skinPreviousPosition(vec4 position) {
    chaos_engineResolvePrevious();
    return vec4(chaos_enginePreviousCentre + chaos_enginePreviousRotation * (chaos_enginePreviousBone * position).xyz, 1.0);
}

// Previous-frame counterparts of chaos_engineLocalPosition and chaos_enginePlace, for motion vectors of hooked vertices.
vec3 chaos_enginePreviousLocalPosition(vec3 position) {
    chaos_engineResolvePrevious();
    return (chaos_enginePreviousBone * vec4(position, 1.0)).xyz * chaos_engineCachedScale;
}

vec3 chaos_enginePlacePrevious(vec3 local) {
    chaos_engineResolvePrevious();
    return chaos_enginePreviousCentre + chaos_enginePreviousRotation * (local / chaos_engineCachedScale);
}

vec3 chaos_skinNormal(vec3 normal) {
    chaos_engineResolve();
    return normalize(chaos_engineCachedRotation * (mat3(chaos_engineCachedBone) * normal));
}

vec4 chaos_skinTangent(vec4 tangent) {
    chaos_engineResolve();
    vec3 skinned = chaos_engineCachedRotation * (mat3(chaos_engineCachedBone) * tangent.xyz);
    return vec4(normalize(skinned), tangent.w);
}

vec4 chaos_lightmapCoord(vec4 skinnedPosition, vec3 skinnedNormal) {
    chaos_engineResolve();
    bool entity = chaos_EngineEntityLayout != 0;
    ivec4 misc = texelFetch(chaos_EngineInstancesI, chaos_engineCachedRecord + (entity ? 5 : 3));
    int packedLight = entity ? misc.x : misc.y;
    return vec4(float(packedLight & 0xFFFF), float((packedLight >> 16) & 0xFFFF), 0.0, 1.0);
}

vec4 chaos_engineEffectParams() {
    chaos_engineResolve();
    int texel = chaos_EngineEntityLayout != 0 ? 8 : 5;
    return texelFetch(chaos_EngineInstancesF, chaos_engineCachedRecord + texel);
}

vec4 chaos_engineColor(vec4 color) {
    chaos_engineResolve();
    int tint = chaos_EngineEntityLayout != 0
        ? texelFetch(chaos_EngineInstancesI, chaos_engineCachedRecord + 4).w
        : texelFetch(chaos_EngineInstancesI, chaos_engineCachedRecord + 3).x;
    vec4 factor = vec4((tint >> 24) & 0xFF, (tint >> 16) & 0xFF, (tint >> 8) & 0xFF, tint & 0xFF) / 255.0;
    if (chaos_EngineEntityLayout != 0) {
        factor.a *= 1.0 - texelFetch(chaos_EngineInstancesF, chaos_engineCachedRecord + 7).w;
    }
    return color * factor;
}

ivec2 chaos_engineOverlay(ivec2 overlay) {
    if (chaos_EngineEntityLayout == 0) {
        return overlay;
    }
    chaos_engineResolve();
    bool hurt = floatBitsToInt(texelFetch(chaos_EngineInstancesF, chaos_engineCachedRecord + 7).x) != 0;
    return hurt ? ivec2(0, 3) : overlay;
}

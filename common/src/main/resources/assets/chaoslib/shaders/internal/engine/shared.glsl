
struct ChaosEngineInstance {
    ivec4 blockPosAndSlot;
    vec4 offsetAndRadius;
    uvec4 pose;
    uvec4 misc;
    uvec4 faceLight;
    vec4 effectParams;
};

const uint CHAOS_ENGINE_FLAG_ACTIVE = 1u;
const uint CHAOS_ENGINE_FLAG_ANIM_TRIGGERED = 1u << 9u;
const uint CHAOS_ENGINE_TARGET_SHIFT = 16u;

const int CHAOS_ENGINE_FACE_POS_X = 0;
const int CHAOS_ENGINE_FACE_NEG_X = 1;
const int CHAOS_ENGINE_FACE_POS_Y = 2;
const int CHAOS_ENGINE_FACE_NEG_Y = 3;
const int CHAOS_ENGINE_FACE_POS_Z = 4;
const int CHAOS_ENGINE_FACE_NEG_Z = 5;

int chaosEngineFaceBit(vec3 worldNormal) {
    if (worldNormal.x > 0.5) return CHAOS_ENGINE_FACE_POS_X;
    if (worldNormal.x < -0.5) return CHAOS_ENGINE_FACE_NEG_X;
    if (worldNormal.y > 0.5) return CHAOS_ENGINE_FACE_POS_Y;
    if (worldNormal.y < -0.5) return CHAOS_ENGINE_FACE_NEG_Y;
    if (worldNormal.z > 0.5) return CHAOS_ENGINE_FACE_POS_Z;
    if (worldNormal.z < -0.5) return CHAOS_ENGINE_FACE_NEG_Z;
    return -1;
}

bool chaosEngineFaceOccluded(ChaosEngineInstance instance, int faceBit) {
    if (faceBit < 0) {
        return false;
    }
    uint mask = (instance.misc.z >> 3) & 0x3Fu;
    return ((mask >> uint(faceBit)) & 1u) != 0u;
}

bool chaosEngineBoundaryFaceOccluded(ChaosEngineInstance instance, int faceBit, vec3 cellPosition, vec3 normal) {
    if (!chaosEngineFaceOccluded(instance, faceBit)) {
        return false;
    }
    int axis = faceBit / 2;
    if (abs(normal[axis]) < 0.999) {
        return false;
    }
    float plane = faceBit % 2 == 0 ? 1.0 : 0.0;
    return abs(cellPosition[axis] - plane) < 1.0e-3;
}

bool chaosEngineSealed(ChaosEngineInstance instance) {
    if (((instance.misc.z >> 3) & 0x3Fu) != 0x3Fu) {
        return false;
    }
    vec3 centre = instance.offsetAndRadius.xyz;
    float radius = instance.offsetAndRadius.w;
    return all(greaterThanEqual(centre - radius, vec3(0.0))) && all(lessThanEqual(centre + radius, vec3(1.0)));
}

ivec2 chaosEngineFaceLightCoord(ChaosEngineInstance instance, int faceBit) {
    if (faceBit < 0) {
        uint packedLight = instance.misc.y;
        return ivec2(int((packedLight >> 4) & 0xFu), int((packedLight >> 20) & 0xFu));
    }

    uint word = faceBit < 4 ? instance.faceLight.x : instance.faceLight.y;
    uint shift = uint(faceBit % 4) * 8u;
    uint packedByte = (word >> shift) & 0xFFu;
    return ivec2(int(packedByte & 0xFu), int((packedByte >> 4) & 0xFu));
}

vec3 chaosEngineRelativeCentre(ChaosEngineInstance instance, ivec3 cameraBlock, vec3 cameraFrac) {
    return vec3(instance.blockPosAndSlot.xyz - cameraBlock) + instance.offsetAndRadius.xyz - cameraFrac;
}

struct ChaosEngineEntityInstance {
    ivec4 prevBlockAndSlot;
    vec4  prevOffsetAndYaw;
    ivec4 currBlockAndFlags;
    vec4  currOffsetAndYaw;
    uvec4 pose;
    uvec4 misc;
    vec4  pitch;
    vec4  effects;
    vec4  effectParams;
};
const uint CHAOS_ENGINE_ENTITY_FLAG_ACTIVE = 1u;

vec3 chaosEngineEntityCentre(ivec3 block, vec3 offset, ivec3 cameraBlock, vec3 cameraFrac) {
    return vec3(block - cameraBlock) + offset - cameraFrac;
}

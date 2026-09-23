// Shared layout for the retained ChaosEngine passes.
// Must stay byte-identical to ChaosEngineBlockTable.RECORD_BYTES / field offsets.

struct ChaosEngineInstance {
    ivec4 blockPosAndSlot;   // xyz = integer world block position, w = draw slot
    vec4 offsetAndRadius;    // xyz = sub-block offset, w = bounding sphere radius
    uvec4 pose;              // x = pose base matrix, y = bucket count, z = bone count,
                              // w = phase (float bits), or trigger time (float bits, seconds) when
                              //     CHAOS_ENGINE_FLAG_ANIM_TRIGGERED is set in misc.z
    uvec4 misc;              // x = tint RGBA8, y = packed light, z = flags, w = anim speed (float bits),
                              // or 1 / clip duration seconds when CHAOS_ENGINE_FLAG_ANIM_TRIGGERED is set
    uvec4 faceLight;         // x = byte-packed light for faces [+X,-X,+Y,-Y] (each byte = (sky<<4)|block),
                              // y = byte0 face +Z light, byte1 face -Z light, bytes 2-3 reserved;
                              // z = trigger start cycle (float bits, [0,1]) when
                              //     CHAOS_ENGINE_FLAG_ANIM_TRIGGERED is set, else reserved; w reserved
    vec4 effectParams;       // ChaosShaderEffect parameters
};

const uint CHAOS_ENGINE_FLAG_ACTIVE = 1u;
// Bits 3-8 of misc.z are the six-bit per-face occlusion mask; bits 1-2 are yaw steps.
const uint CHAOS_ENGINE_FLAG_ANIM_TRIGGERED = 1u << 9u;
const uint CHAOS_ENGINE_FLAG_ANIM_TARGET_OPEN = 1u << 10u;

// Face bits, indexed by axis-aligned local/world face normal after yaw rotation. Bit i of misc.z's
// occlusion mask (bits 3-8) set means that face is hidden behind an occluding neighbour voxel.
const int CHAOS_ENGINE_FACE_POS_X = 0;
const int CHAOS_ENGINE_FACE_NEG_X = 1;
const int CHAOS_ENGINE_FACE_POS_Y = 2;
const int CHAOS_ENGINE_FACE_NEG_Y = 3;
const int CHAOS_ENGINE_FACE_POS_Z = 4;
const int CHAOS_ENGINE_FACE_NEG_Z = 5;

/** Classifies a normalized, axis-aligned world-space normal into one of the six face bits, or -1. */
int chaosEngineFaceBit(vec3 worldNormal) {
    if (worldNormal.x > 0.5) return CHAOS_ENGINE_FACE_POS_X;
    if (worldNormal.x < -0.5) return CHAOS_ENGINE_FACE_NEG_X;
    if (worldNormal.y > 0.5) return CHAOS_ENGINE_FACE_POS_Y;
    if (worldNormal.y < -0.5) return CHAOS_ENGINE_FACE_NEG_Y;
    if (worldNormal.z > 0.5) return CHAOS_ENGINE_FACE_POS_Z;
    if (worldNormal.z < -0.5) return CHAOS_ENGINE_FACE_NEG_Z;
    return -1;
}

/** Returns true when the given face bit is marked occluded by a neighbouring voxel. */
bool chaosEngineFaceOccluded(ChaosEngineInstance instance, int faceBit) {
    if (faceBit < 0) {
        return false;
    }
    uint mask = (instance.misc.z >> 3) & 0x3Fu;
    return ((mask >> uint(faceBit)) & 1u) != 0u;
}

/** Returns the (block, sky) light nibbles for a face bit as a LightTexture-style ivec2, or the flat
 * per-instance light when faceBit is -1 (non-axis-aligned geometry). */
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

/** Returns the camera-relative centre of an instance, in blocks. */
vec3 chaosEngineRelativeCentre(ChaosEngineInstance instance, ivec3 cameraBlock, vec3 cameraFrac) {
    return vec3(instance.blockPosAndSlot.xyz - cameraBlock) + instance.offsetAndRadius.xyz - cameraFrac;
}

struct ChaosEngineEntityInstance {
    ivec4 prevBlockAndSlot;    // xyz = previous integer world block position, w = draw slot
    vec4  prevOffsetAndYaw;    // xyz = previous sub-block offset, w = previous body yaw radians
    ivec4 currBlockAndFlags;   // xyz = current integer world block position, w = flags
    vec4  currOffsetAndYaw;    // xyz = current sub-block offset, w = current body yaw radians
    uvec4 pose;                // x = pose base matrix, y = bucket count, z = bone count, w = tint RGBA8
    uvec4 misc;                // x = packed light, y = phase (float bits), z = anim speed (float bits),
                                // w = bounding sphere radius (float bits)
    vec4  pitch;               // x = previous pitch radians, y = current pitch radians, z/w reserved
    vec4  effects;             // x = damage tint ARGB8 (float bits, alpha = strength), y = death start
                                // seconds, z = death roll radians (0 = alive),
                                // w = transparency (1 - opacity)
    vec4  effectParams;        // ChaosShaderEffect parameters
};
const uint CHAOS_ENGINE_ENTITY_FLAG_ACTIVE = 1u;

/** Returns the camera-relative centre of one stored tick of an entity instance, in blocks. */
vec3 chaosEngineEntityCentre(ivec3 block, vec3 offset, ivec3 cameraBlock, vec3 cameraFrac) {
    return vec3(block - cameraBlock) + offset - cameraFrac;
}

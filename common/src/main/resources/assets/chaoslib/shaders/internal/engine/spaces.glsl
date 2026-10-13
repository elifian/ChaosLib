layout(std430, binding = CHAOS_BINDING_ENGINE_SPACES) readonly buffer ChaosEngineSpaceTable {
    vec4 chaosEngineSpaceRecords[];
};

uint chaosEngineSpace(ChaosEngineInstance instance) {
    return instance.faceLight.y >> uint(CHAOS_BLOCK_SPACE_SHIFT);
}

vec3 chaosEngineSpacePoint(uint space, ivec3 block, vec3 local) {
    uint base = space * uint(CHAOS_SPACE_RECORD_TEXELS);
    ivec3 anchor = floatBitsToInt(chaosEngineSpaceRecords[base + 3u].xyz);
    vec4 point = vec4(vec3(block - anchor) + local, 1.0);
    return vec3(
        dot(chaosEngineSpaceRecords[base], point),
        dot(chaosEngineSpaceRecords[base + 1u], point),
        dot(chaosEngineSpaceRecords[base + 2u], point));
}

vec3 chaosEngineSpaceVector(uint space, vec3 vector) {
    uint base = space * uint(CHAOS_SPACE_RECORD_TEXELS);
    return vec3(
        dot(chaosEngineSpaceRecords[base].xyz, vector),
        dot(chaosEngineSpaceRecords[base + 1u].xyz, vector),
        dot(chaosEngineSpaceRecords[base + 2u].xyz, vector));
}

float chaosEngineSpaceScale(uint space) {
    return chaosEngineSpaceRecords[space * uint(CHAOS_SPACE_RECORD_TEXELS) + 3u].w;
}

vec3 chaosEngineInstanceCentre(ChaosEngineInstance instance, ivec3 cameraBlock, vec3 cameraFrac) {
    uint space = chaosEngineSpace(instance);
    if (space == 0u) {
        return chaosEngineRelativeCentre(instance, cameraBlock, cameraFrac);
    }
    return chaosEngineSpacePoint(space, instance.blockPosAndSlot.xyz, instance.offsetAndRadius.xyz);
}

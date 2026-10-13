#include "/assets/minecraft/shaders/include/chaos_bone_transform.glsl"
in vec3 Position;
in int BoneIndex;
in vec3 Normal;
in vec4 Tangent;

uniform samplerBuffer BonePoseSampler;
uniform int BonePoseBase;
uniform ivec2 LightUV;
uniform int UseBoneLightSampler;
uniform int BoneDataResolved;
uniform isamplerBuffer BoneLightSampler;

out vec3 TfPosition;
flat out int TfUV2Packed;
flat out int TfNormalPacked;
flat out int TfTangentPacked;

vec4 readBonePoseTexel(int texelIndex) {
    return texelFetch(BonePoseSampler, BonePoseBase + texelIndex);
}

mat4 readBonePoseData(int boneIndex) {
    int base = boneIndex * 4;
    return mat4(
        readBonePoseTexel(base),
        readBonePoseTexel(base + 1),
        readBonePoseTexel(base + 2),
        readBonePoseTexel(base + 3)
    );
}

mat4 buildLocalMatrix(int boneIndex) {
    return chaos_boneLocalMatrix(readBonePoseData(boneIndex));
}

mat4 resolveBoneMatrix(int boneIndex) {
    if (BoneDataResolved != 0) {
        return readBonePoseData(boneIndex);
    }

    mat4 finalMatrix = mat4(1.0);
    int current = boneIndex;
    for (int i = 0; i < 1024; i++) {
        if (current < 0) {
            break;
        }

        mat4 pose = readBonePoseData(current);
        finalMatrix = buildLocalMatrix(current) * finalMatrix;
        current = int(round(pose[0].w));
    }
    return finalMatrix;
}

int packShort2(ivec2 value) {
    return (value.x & 65535) | ((value.y & 65535) << 16);
}

int packNormal(vec3 value) {
    ivec3 packedNormal = ivec3(round(clamp(value, -1.0, 1.0) * 127.0));
    ivec3 encodedNormal = (packedNormal + 256) & 255;
    return encodedNormal.x | (encodedNormal.y << 8) | (encodedNormal.z << 16);
}

int packTangent(vec4 value) {
    ivec4 packedTangent = ivec4(round(clamp(value, -1.0, 1.0) * 127.0));
    ivec4 encodedTangent = (packedTangent + 256) & 255;
    return encodedTangent.x | (encodedTangent.y << 8) | (encodedTangent.z << 16) | (encodedTangent.w << 24);
}

int resolvePackedLight(int boneIndex) {
    if (UseBoneLightSampler != 0) {
        return texelFetch(BoneLightSampler, boneIndex).r;
    }

    return packShort2(LightUV);
}

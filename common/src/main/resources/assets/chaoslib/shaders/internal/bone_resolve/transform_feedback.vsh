#version 150

#include "/assets/minecraft/shaders/include/chaos_bone_transform.glsl"

in int BoneIndex;
in int BoneDepth;

uniform samplerBuffer LocalBonePoseSampler;
uniform int LocalPoseBase;
uniform samplerBuffer PreviousResolvedBoneSampler;
uniform int ResolveDepth;

out vec4 TfPose0;
out vec4 TfPose1;
out vec4 TfPose2;
out vec4 TfPose3;

vec4 readLocalPoseTexel(int texelIndex) {
    return texelFetch(LocalBonePoseSampler, LocalPoseBase + texelIndex);
}

mat4 readLocalPose(int boneIndex) {
    int base = boneIndex * 4;
    return mat4(
        readLocalPoseTexel(base),
        readLocalPoseTexel(base + 1),
        readLocalPoseTexel(base + 2),
        readLocalPoseTexel(base + 3)
    );
}

mat4 readResolvedPose(int boneIndex) {
    int base = boneIndex * 4;
    return mat4(
        texelFetch(PreviousResolvedBoneSampler, base),
        texelFetch(PreviousResolvedBoneSampler, base + 1),
        texelFetch(PreviousResolvedBoneSampler, base + 2),
        texelFetch(PreviousResolvedBoneSampler, base + 3)
    );
}

mat4 buildLocalMatrix(int boneIndex) {
    return chaos_boneLocalMatrix(readLocalPose(boneIndex));
}

void main() {
    mat4 localPose = readLocalPose(BoneIndex);
    int parentIndex = int(round(localPose[0].w));
    mat4 finalMatrix = readResolvedPose(BoneIndex);

    if (BoneDepth == ResolveDepth) {
        mat4 parentMatrix = parentIndex < 0 ? mat4(1.0) : readResolvedPose(parentIndex);
        finalMatrix = parentMatrix * buildLocalMatrix(BoneIndex);
    }

    TfPose0 = finalMatrix[0];
    TfPose1 = finalMatrix[1];
    TfPose2 = finalMatrix[2];
    TfPose3 = finalMatrix[3];
}

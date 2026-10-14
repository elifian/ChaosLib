#include "/assets/minecraft/shaders/include/chaos_colored_light.glsl"

in vec3 chaos_WorldPos;
in vec3 chaos_SkyColor;
in vec3 chaos_AmbientColor;
uniform vec3 chaos_CameraWorldPos;
uniform vec3 chaos_ColorVolumeOrigin;
uniform vec3 chaos_ColorVolumeSize;
uniform samplerBuffer chaos_ColorVolumeSampler;

vec4 chaos_sampleColorLight() {
    vec3 cameraBlock = floor(chaos_CameraWorldPos);
    vec3 normal = chaos_facingViewer(cross(dFdx(chaos_WorldPos), dFdy(chaos_WorldPos)), -chaos_WorldPos);
    return chaos_sampleColorVolume(chaos_ColorVolumeSampler, ivec3(chaos_ColorVolumeOrigin),
            ivec3(chaos_ColorVolumeSize), ivec3(cameraBlock), chaos_CameraWorldPos - cameraBlock + chaos_WorldPos,
            normal);
}

#ifndef OIT_ALPHA_ONLY
#include "/assets/minecraft/shaders/include/chaos_colored_light.glsl"

layout(location = 12) in vec3 chaos_WorldPos;
layout(location = 13) in vec3 chaos_SkyColor;
layout(location = 14) in vec3 chaos_Shade;

layout(std140) uniform ChaosColorVolume {
    ivec4 chaos_CameraBlock;
    ivec4 chaos_ColorVolumeOrigin;
    ivec4 chaos_ColorVolumeSize;
    vec4 chaos_CameraOffset;
};

uniform samplerBuffer ChaosColorVolumeSampler;

vec4 chaos_applyColoredLight(vec4 color, vec4 vertexColor) {
    if (chaos_ColorVolumeSize.x == 0) {
        return color * vertexColor;
    }
    vec3 normal = chaos_facingViewer(cross(dFdx(chaos_WorldPos), dFdy(chaos_WorldPos)), -chaos_WorldPos);
    vec4 levels = chaos_sampleColorVolume(ChaosColorVolumeSampler, chaos_ColorVolumeOrigin.xyz, chaos_ColorVolumeSize.xyz,
            chaos_CameraBlock.xyz, chaos_CameraOffset.xyz + chaos_WorldPos, normal);
    if (levels.a <= 0.0) {
        return color * vertexColor;
    }
    vec3 lit = chaos_coloredSurface(color.rgb, levels, chaos_coloredSurfaceTint)
            * chaos_coloredLight(vertexColor.rgb, chaos_SkyColor, chaos_Shade, levels);
    return vec4(lit, color.a * vertexColor.a);
}
#else
vec4 chaos_applyColoredLight(vec4 color, vec4 vertexColor) {
    return color * vertexColor;
}
#endif

#version 150

#moj_import <fog.glsl>
#moj_import <chaos_colored_light.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform ivec3 ColoredLightVolumeOrigin;
uniform ivec3 ColoredLightVolumeSize;
uniform samplerBuffer ColoredLightVolumeSampler;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in vec3 chaos_WorldPos;
in vec3 chaos_CameraPos;
in vec3 chaos_SkyColor;
in vec3 chaos_Shade;
in vec3 chaos_Normal;
in vec4 normal;

out vec4 fragColor;

vec4 chaos_sampleColorLight() {
    vec3 normal = chaos_facingViewer(chaos_Normal, chaos_CameraPos - chaos_WorldPos);
    return chaos_sampleColorVolume(ColoredLightVolumeSampler, ColoredLightVolumeOrigin, ColoredLightVolumeSize,
            ivec3(0), chaos_WorldPos, normal);
}

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vec4(1.0, 1.0, 1.0, vertexColor.a) * ColorModulator;
    if (color.a < 0.5) {
        discard;
    }

    vec4 chaos_levels = chaos_sampleColorLight();
    if (chaos_levels.a > 0.0) {
        color.rgb = chaos_coloredSurface(color.rgb, chaos_levels, chaos_coloredSurfaceTint)
                * chaos_coloredLight(vertexColor.rgb, chaos_SkyColor, chaos_Shade, chaos_levels);
    } else {
        color.rgb *= vertexColor.rgb;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}

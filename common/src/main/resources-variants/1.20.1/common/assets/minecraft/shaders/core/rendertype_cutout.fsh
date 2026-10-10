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

int chaosLightVolumeIndex(ivec3 world, ivec3 size) {
    ivec3 sections = size >> 4;
    ivec3 ring = ((world >> 4) + sections * 262144) % sections;
    ivec3 inner = world & 15;
    return ((ring.y + sections.y * (ring.x + sections.x * ring.z)) << 12) | inner.x | (inner.z << 4) | (inner.y << 8);
}

vec4 chaos_colorAt(ivec3 voxel) {
    ivec3 local = voxel - ColoredLightVolumeOrigin;
    if (any(lessThan(local, ivec3(0))) || any(greaterThanEqual(local, ColoredLightVolumeSize))) {
        return vec4(0.0);
    }
    return texelFetch(ColoredLightVolumeSampler, chaosLightVolumeIndex(voxel, ColoredLightVolumeSize));
}

vec4 chaos_sampleColorLight() {
    vec3 faceNormal = chaos_Normal;
    float normalLength = length(faceNormal);
    if (normalLength > 0.0) {
        faceNormal /= normalLength;
        faceNormal *= dot(faceNormal, chaos_CameraPos - chaos_WorldPos) < 0.0 ? -1.0 : 1.0;
    }
    vec3 local = chaos_WorldPos + faceNormal * 0.501 - vec3(0.5);
    ivec3 base = ivec3(floor(local));
    vec3 weight = fract(local);
    vec4 lower = mix(chaos_colorAt(base), chaos_colorAt(base + ivec3(1, 0, 0)), weight.x);
    vec4 upper = mix(chaos_colorAt(base + ivec3(0, 1, 0)), chaos_colorAt(base + ivec3(1, 1, 0)), weight.x);
    vec4 nearColor = mix(lower, upper, weight.y);
    lower = mix(chaos_colorAt(base + ivec3(0, 0, 1)), chaos_colorAt(base + ivec3(1, 0, 1)), weight.x);
    upper = mix(chaos_colorAt(base + ivec3(0, 1, 1)), chaos_colorAt(base + ivec3(1, 1, 1)), weight.x);
    return mix(nearColor, mix(lower, upper, weight.y), weight.z);
}

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vec4(1.0, 1.0, 1.0, vertexColor.a) * ColorModulator;
    if (color.a < 0.1) {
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

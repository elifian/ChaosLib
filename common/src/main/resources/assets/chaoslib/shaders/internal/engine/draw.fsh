#version 430 core

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;

uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float AlphaCutoff;
uniform vec3 Light0Direction;
uniform vec3 Light1Direction;

in vec2 vTexCoord;
in vec4 vColor;
flat in ivec2 vLightCoord;
in float vFogDistance;
in vec3 vNormal;
flat in int vFaceVisible;

out vec4 fragColor;

void main() {
    if (vFaceVisible == 0) {
        discard;
    }

    vec4 texel = texture(Sampler0, vTexCoord) * vColor;
    if (texel.a < AlphaCutoff) {
        discard;
    }

    vec3 normal = normalize(vNormal);
    float light0 = max(dot(normal, Light0Direction), 0.0);
    float light1 = max(dot(normal, Light1Direction), 0.0);
    float diffuse = min(1.0, 0.4 + 0.6 * (light0 + light1));

    vec4 lightmap = texelFetch(Sampler2, vLightCoord, 0);
    vec3 shaded = texel.rgb * lightmap.rgb * diffuse;

    float fogFactor = clamp((vFogDistance - FogStart) / max(FogEnd - FogStart, 1.0e-4), 0.0, 1.0);
    fragColor = vec4(mix(shaded, FogColor.rgb, fogFactor * FogColor.a), texel.a);
}

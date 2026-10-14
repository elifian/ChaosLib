#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform int FogShape;
uniform vec3 CameraWorldPos;
uniform mat4 ChaosViewInverse;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 chaos_WorldPos;
out vec3 chaos_CameraPos;
out vec3 chaos_SkyColor;
out vec3 chaos_Shade;
out vec3 chaos_Normal;
out vec4 normal;

void main() {
    vec3 pos = Position + ChunkOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(ModelViewMat, pos, FogShape);
    vertexColor = Color * minecraft_sample_lightmap(Sampler2, UV2);
    texCoord0 = UV0;
    mat4 chaos_ModelToWorld = ChaosViewInverse * ModelViewMat;
    chaos_WorldPos = (chaos_ModelToWorld * vec4(pos, 1.0)).xyz + CameraWorldPos;
    chaos_CameraPos = CameraWorldPos;
    chaos_Normal = mat3(chaos_ModelToWorld) * Normal;
    chaos_Shade = Color.rgb;
    chaos_SkyColor = Color.rgb * texture(Sampler2, vec2(0.5 / 16.0, clamp(float(UV2.y) / 256.0, 0.5 / 16.0,
            15.5 / 16.0))).rgb;
    normal = ProjMat * ModelViewMat * vec4(Normal, 0.0);
}

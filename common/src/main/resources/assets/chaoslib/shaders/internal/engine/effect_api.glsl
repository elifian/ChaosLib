struct ChaosEffectVertex {
    vec3 position;
    vec3 normal;
    vec2 uv;
    vec4 color;
    int bone;
};

struct ChaosEffectFragment {
    vec4 color;
    vec2 uv;
    vec3 normal;
    float emissive;
    int bone;
    vec4 mask;
};

// Instance origin relative to the camera in world orientation (a block's centre, an entity's position), set before the
// vertex hook runs; hooks that turn geometry towards the camera read it.
vec3 chaosEffectOrigin;

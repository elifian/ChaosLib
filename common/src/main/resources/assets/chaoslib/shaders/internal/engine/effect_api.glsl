// Types seen by ChaosShaderEffect hooks; see that class for the contract.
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

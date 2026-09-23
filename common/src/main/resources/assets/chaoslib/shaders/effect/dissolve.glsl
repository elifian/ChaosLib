// params.x = progress in [0, 1] (0 = intact, 1 = gone), params.yzw = colour of the burning edge.
float chaosDissolveNoise(vec2 cell) {
    return fract(sin(dot(cell, vec2(12.9898, 78.233))) * 43758.5453);
}

void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
    if (params.x <= 0.0) {
        return;
    }
    float noise = chaosDissolveNoise(floor(f.uv * 256.0));
    if (noise < params.x) {
        discard;
    }
    if (noise < params.x + 0.08) {
        f.color.rgb = params.yzw;
        f.emissive = 1.0;
    }
}

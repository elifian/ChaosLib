void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
    f.emissive = clamp(params.x, 0.0, 1.0);
}

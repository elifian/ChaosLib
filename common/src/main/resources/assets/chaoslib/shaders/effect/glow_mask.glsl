void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
    f.emissive = max(f.emissive, clamp(f.mask.a * params.x, 0.0, 1.0));
}

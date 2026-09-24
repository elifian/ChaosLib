void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
    f.color.rgb = mix(f.color.rgb, params.rgb, clamp(params.a, 0.0, 1.0));
}

// params.rgb = overlay colour, params.a = strength in [0, 1].
void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
    f.color.rgb = mix(f.color.rgb, params.rgb, clamp(params.a, 0.0, 1.0));
}

// params.x = glow strength in [0, 1], params.y = index of the glowing bone (see ChaosShaderEffect.boneIndex).
void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
    if (f.bone == int(params.y + 0.5)) {
        f.emissive = max(f.emissive, clamp(params.x, 0.0, 1.0));
    }
}

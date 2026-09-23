// params: x = strength [0, 1], y = colour cycles per second, z = hue bands across the texture
vec3 chaosRainbowHue(float hue) {
    return clamp(abs(fract(hue + vec3(0.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
}

void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
    float luma = dot(f.color.rgb, vec3(0.299, 0.587, 0.114));
    float hue = time * params.y + (f.uv.x + f.uv.y) * params.z;
    vec3 rainbow = chaosRainbowHue(hue) * (0.35 + luma * 1.3);
    f.color.rgb = mix(f.color.rgb, rainbow, clamp(params.x, 0.0, 1.0));
}

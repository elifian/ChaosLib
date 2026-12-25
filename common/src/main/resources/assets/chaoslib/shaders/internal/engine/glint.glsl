// glint.fsh over an enchanted layer, at ARMOR_ENTITY_GLINT_TEXTURING's coordinates. params: x, y the texture's scroll
// as vanilla computes it from the clock, z the glint strength, w the scale. Texels under 0.1 alpha add nothing.
vec3 chaosGlint(sampler2D glint, vec2 uv, vec4 params) {
    const float GLINT_TURN = 0.17453292;
    vec2 scaled = uv * params.w;
    vec2 coord = vec2(cos(GLINT_TURN) * scaled.x - sin(GLINT_TURN) * scaled.y, sin(GLINT_TURN) * scaled.x + cos(GLINT_TURN) * scaled.y) + vec2(-params.x, params.y);
    // fract repeats the texture where the sampler clamps, as the Vulkan executor's samplers of Minecraft textures do.
    vec4 texel = texture(glint, fract(coord));
    return texel.a >= 0.1 ? texel.rgb * params.z : vec3(0.0);
}
